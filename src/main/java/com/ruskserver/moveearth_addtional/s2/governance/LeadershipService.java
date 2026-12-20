package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.Nation;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Government;

public final class LeadershipService {
    private LeadershipService() {}

    private static LeadershipTerm newTerm(GovernanceSavedData data, UUID nation, UUID owner, long now) {
        var term=new LeadershipTerm(owner,data.government(nation),now);
        term.timing=OfficeTimingService.current(data,nation,term.mode);
        return term;
    }

    private static LeadershipTerm current(GovernanceSavedData data, Nation n, long now) {
        var term = data.terms.get(n.id());
        if (term == null || !term.owner.equals(n.ownerId()) || term.mode != data.government(n.id())) {
            term = newTerm(data,n.id(),n.ownerId(),now);
            data.terms.put(n.id(),term);
            data.setDirty();
        }
        return term;
    }

    public static void presence(ServerPlayer player, long now) {
        var nation = NationSavedData.get(player.server).nationFor(player.getUUID()).orElse(null);
        if (nation == null || !nation.ownerId().equals(player.getUUID())) return;
        var data = GovernanceSavedData.get(player.server);
        current(data,nation,now).lastPresent = now;
        data.setDirty();
    }

    static void tick(MinecraftServer server, GovernanceSavedData data, long now) {
        var nations = NationSavedData.get(server);
        if (data.terms.keySet().retainAll(nations.nations().keySet())) data.setDirty();
        for (var n : nations.nations().values()) {
            var term = current(data,n,now);
            if (server.getPlayerList().getPlayer(term.owner) != null && now - term.lastPresent >= 1200) {
                term.lastPresent = now;
                data.setDirty();
            }
            // A single citizen holds office uncontested. Do not leave a zero-minute term on screen.
            if (term.mode == Government.DEMOCRACY && term.ballot == null && n.members().size()==1
                    && now >= term.start + term.timing.termTicks()) {
                data.terms.put(n.id(),newTerm(data,n.id(),term.owner,now));
                data.setDirty();
                continue;
            }
            UUID next;
            if (term.mode == Government.MONARCHY) {
                if (term.heir == null) continue;
                if (!n.members().containsKey(term.heir)) {
                    term.heir = null;
                    data.setDirty();
                    continue;
                }
                next = term.successor(n.members().keySet(),now,SiegeSavedData.get(server).isNationLocked(n.id()));
                if (next == null) continue;
            } else {
                if (term.due(now) && n.members().size()>1 && ReformService.pending(data,n.id())==null) {
                    term.begin(n.members().keySet(),now,now-term.lastPresent >= term.timing.absenceTicks());
                    data.setDirty();
                    announce(server,n,"election_open");
                }
                if (term.ballot == null || now < term.deadline) continue;
                if (SiegeSavedData.get(server).isNationLocked(n.id())) continue;
                next = term.winner(n.members().keySet());
            }
            if (!next.equals(term.owner) && !nations.transferOwner(term.owner,next,nations.revision(),false).success()) continue;
            data.terms.put(n.id(),newTerm(data,n.id(),next,now));
            data.setDirty();
            announce(server,n,"office_result",n.members().get(next).lastKnownName());
        }
    }

    static void announce(MinecraftServer server,Nation n,String key,Object... args) {
        var message = MoveEarthMessage.info(GovernanceService.text(key,args));
        for (UUID id : n.members().keySet()) {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) player.sendSystemMessage(message);
        }
    }

    static String edit(ServerPlayer player, Nation n, GovernanceSavedData data, UUID target, CompoundTag input, long now) {
        var term = current(data,n,now);
        UUID actor = player.getUUID();
        if (!input.hasUUID("Nation") || !n.id().equals(input.getUUID("Nation")) ||
                !input.hasUUID("Leader") || !term.owner.equals(input.getUUID("Leader")) ||
                input.getLong("Start") != term.start) return "conflict";
        switch (input.getString("Operation")) {
            case "timing" -> { return OfficeTimingService.submit(player,n,data,term,input,now); }
            case "reform" -> {
                if (!term.mode.name().equals(input.getString("Mode")))return "conflict";
                return ReformService.propose(player,n,data,target,now);
            }
            case "elect" -> {
                var p=ReformService.pending(data,n.id());
                if(p!=null && p.change!=null && p.change.election!=null){
                    if(ReformService.locked(player.server,n.id()))return "siege";
                    term=p.change.election;
                }
                if (!input.hasUUID("Ballot") || !term.cast(input.getUUID("Ballot"),actor,target,n.members().keySet(),now))
                    return "conflict";
            }
            case "resign" -> {
                if (ReformService.pending(data,n.id())!=null || term.mode != Government.DEMOCRACY || !actor.equals(term.owner) ||
                        term.ballot != null || n.members().size()<2) return "unavailable";
                term.begin(n.members().keySet(),now,true);
                announce(player.server,n,"election_open");
            }
            case "appoint", "revoke" -> {
                if (term.mode != Government.MONARCHY || !actor.equals(term.owner) ||
                        !n.members().containsKey(target) || actor.equals(target)) return "unavailable";
                if ("revoke".equals(input.getString("Operation"))) {
                    if (!target.equals(term.heir)) return "conflict";
                    term.heir = null;
                } else term.heir = target;
            }
            default -> { return "invalid"; }
        }
        data.setDirty();
        return "office_saved";
    }

    static void view(CompoundTag tag, GovernanceSavedData data, Nation n, UUID actor, long now) {
        var term = current(data,n,now);
        tag.putLong("Start",term.start);
        tag.put("Timing",term.timing.save());
        OfficeTimingService.view(tag,data,n.id(),actor,n.members().keySet(),now);
        var p=ReformService.pending(data,n.id());
        if(p!=null && p.change!=null && p.change.election!=null)term=p.change.election;
        tag.putLong("Until",term.ballot == null ? term.start + term.timing.termTicks() : term.deadline);
        if (term.heir != null) tag.putUUID("Heir",term.heir);
        if (term.ballot != null) {
            tag.putUUID("Ballot",term.ballot);
            tag.putBoolean("Eligible",term.electorate.contains(actor) && now < term.deadline && !(tag.hasUUID("Reform") && tag.getBoolean("Locked")));
            tag.putBoolean("Replacement",term.replacement);
        }
        var counts = term.totals(n.members().keySet());
        var members = new ListTag();
        for (var member : n.members().values()) {
            var row = new CompoundTag();
            row.putUUID("Id",member.id());
            row.putString("Name",member.lastKnownName());
            row.putBoolean("Candidate",term.candidate(member.id()));
            row.putBoolean("Chosen",member.id().equals(term.votes.get(actor)));
            row.putInt("Count",counts.getOrDefault(member.id(),0));
            members.add(row);
        }
        tag.put("Roster",members);
    }
}
