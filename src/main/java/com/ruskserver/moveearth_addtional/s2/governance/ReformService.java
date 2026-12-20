package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceService.text;

final class ReformService {
    private ReformService() {}

    static boolean locked(MinecraftServer server,UUID nation) {
        // Diplomatic plays will share this gate when the pre-war phase exists.
        return SiegeSavedData.get(server).isNationLocked(nation);
    }

    static Proposal pending(GovernanceSavedData data,UUID id) {
        return data.proposals().stream().filter(p->p.pending() && p.terms.kind()==Kind.GOVERNMENT &&
                p.terms.host().equals(id)).findFirst().orElse(null);
    }

    private static Proposal active(GovernanceSavedData data,UUID id) {
        return data.proposals().stream().filter(p->p.active() && p.terms.kind()==Kind.GOVERNMENT &&
                p.terms.host().equals(id)).findFirst().orElse(null);
    }

    static long cooldown(GovernanceSavedData data,UUID id,long now) {
        var prior=active(data,id);
        return prior==null ? 0 : Math.max(0,prior.effectiveAt+GovernmentTransition.COOLDOWN-now);
    }

    static String propose(ServerPlayer player,NationSavedData.Nation n,GovernanceSavedData data,
                          UUID target,long now) {
        if (locked(player.server,n.id())) return "siege";
        if (OfficeTimingService.pending(data,n.id())!=null || pending(data,n.id())!=null || cooldown(data,n.id(),now)>0) return "conflict";
        var office=data.terms.get(n.id());
        if (office.ballot!=null) return "closed";
        boolean toKing=data.government(n.id())==Government.DEMOCRACY;
        if (toKing && !n.members().containsKey(target)) return "conflict";
        var prior=active(data,n.id());
        var title=toKing ? n.members().get(target).lastKnownName() : Government.DEMOCRACY.name();
        var terms=new Terms(Kind.GOVERNMENT,title,"",n.id(),null,player.level().dimension().location(),
                Set.of(),false,toKing?Government.MONARCHY:Government.DEMOCRACY,List.of());
        var input=encode(terms);
        input.putString("Operation",prior==null?"ENACT":"AMEND");
        if (prior!=null) input.putUUID("Replaces",prior.id);
        return GovernanceService.propose(player,UUID.randomUUID(),input,data,n,now,
                new GovernmentTransition(toKing?target:null));
    }

    static void advance(MinecraftServer server,GovernanceSavedData data,Proposal p,long now) {
        var nations=NationSavedData.get(server);
        var n=nations.nation(p.terms.host()).orElseThrow();
        var change=p.change;
        if (change==null || (change.nominee!=null && !n.members().containsKey(change.nominee))) {
            if (p.state==State.TRANSITION)
                server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.info(text("reform_lapsed",n.name())),false);
            if(change!=null)change.election=null;
            p.state=State.EXPIRED;
            data.changed();
            GovernanceService.inform(server,p,"expired");
            return;
        }
        boolean paused=locked(server,n.id());
        if (p.state==State.APPROVED && !paused) {
            p.state=State.TRANSITION;
            change.last=now;
            data.changed();
            broadcast(server,n,p,"reform_started");
        }
        if (p.state!=State.TRANSITION) return;
        boolean hadElection=change.election!=null;
        if (change.last!=now) {
            change.advance(now,paused,n.ownerId(),n.members().keySet());
            data.setDirty();
        }
        if (!hadElection && change.election!=null && change.election.ballot!=null)
            LeadershipService.announce(server,n,"election_open");
        if (paused || change.remaining()>0) return;
        UUID winner=change.winner(n.ownerId(),n.members().keySet());
        if (winner==null) return;
        if (!winner.equals(n.ownerId()) && !nations.transferOwner(n.ownerId(),winner,nations.revision(),false).success()) return;
        var old=active(data,n.id());
        if (old!=null) old.state=State.SUPERSEDED;
        p.state=State.ACTIVE;
        p.effectiveAt=now;
        change.election=null;
        data.government(n.id(),p.terms.government());
        broadcast(server,n,p,"reform_completed");
        LeadershipService.announce(server,n,"office_result",n.members().get(winner).lastKnownName());
    }

    private static void broadcast(MinecraftServer server,NationSavedData.Nation n,Proposal p,String key) {
        var mode=text("government."+p.terms.government().name().toLowerCase(Locale.ROOT));
        server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.info(text(key,n.name(),mode)),false);
    }

    static net.minecraft.network.chat.Component title(Proposal p) {
        if(p.timing!=null)return p.timing.description(p.terms.government());
        if(p.change==null)return net.minecraft.network.chat.Component.literal(p.terms.title());
        return p.change.nominee==null?text("target_dem"):text("target_king",p.terms.title());
    }

    static void view(CompoundTag tag,ServerPlayer actor,GovernanceSavedData data,NationSavedData.Nation n,long now) {
        tag.putBoolean("Locked",locked(actor.server,n.id()));
        tag.putLong("Cooldown",cooldown(data,n.id(),now));
        var p=pending(data,n.id());
        if (p==null || p.change==null) return;
        tag.putUUID("Reform",p.id);
        tag.putString("Phase",p.state.name());
        tag.putLong("Remaining",p.state==State.VOTING?Math.max(0,p.deadline-now):p.change.remaining());
        if (p.change.nominee!=null) tag.putUUID("Nominee",p.change.nominee);
        var approval=p.approvals.get(n.id());
        tag.putBoolean("MayVote",p.state==State.VOTING && !approval.ratified &&
                canVote(approval.government,actor.getUUID(),n.ownerId(),approval.electorate));
        tag.putInt("Required",approval.government==Government.MONARCHY?1:approval.electorate.size()/2+1);
        tag.putInt("For",(int)approval.votes.entrySet().stream().filter(v->v.getValue()&&n.members().containsKey(v.getKey())).count());
        if (approval.votes.containsKey(actor.getUUID())) tag.putString("Mine",approval.votes.get(actor.getUUID())?"yes":"no");
    }
}
