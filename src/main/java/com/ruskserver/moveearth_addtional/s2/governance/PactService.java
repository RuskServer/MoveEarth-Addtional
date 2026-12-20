package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.SiegeRecord;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;

public final class PactService {
    private PactService(){}
    public static void death(ServerPlayer victim,ServerPlayer killer){
        if(killer==null||victim==null||!OpenTimeService.isOpen(victim.server)||RealPlayers.real(killer)==null||RealPlayers.real(victim)==null||victim==killer
                ||victim.isCreative()||killer.isCreative()||victim.isSpectator()||killer.isSpectator()
                ||killer.level()!=victim.level()||victim.level().dimension().equals(ShipyardService.DESIGN)
                ||victim.level().dimension().equals(PvpMatchManager.ARENA)
                ||PvpMatchManager.INSTANCE.isActive(killer)||PvpMatchManager.INSTANCE.isActive(victim))return;
        var server=victim.server;
        var nations=NationSavedData.get(server);
        var actor=nations.nationIdFor(killer.getUUID()).orElse(null);
        var target=nations.nationIdFor(victim.getUUID()).orElse(null);
        if(actor==null||target==null||actor.equals(target)||nations.isAllied(actor,target))return;
        var data=GovernanceSavedData.get(server);
        if(data.nonAggression(actor,target)||SiegeSavedData.get(server).isPeaceTruceActive(actor,target))return;
        long now=OpenTimeService.now(server);
        for(var p:data.proposals()){
            var b=p.terms.pact().bounty();
            if(b==null||!p.active()||!b.matches(target,victim.getUUID())||!p.terms.parties().contains(actor)
                    ||p.terms.host().equals(actor)||p.terms.parties().contains(target))continue;
            if(EconomyLedgerSavedData.get(server).rewards.pay(p,killer.getUUID(),victim.getUUID(),now))
                killer.sendSystemMessage(MoveEarthMessage.info(GovernanceService.text("pact.reward_paid",p.terms.title(),b.amount())));
        }
    }
    static boolean validTarget(NationSavedData data,Terms t){
        var b=t.pact().bounty();
        if(b==null)return true;
        var country=data.nation(b.target()).orElse(null);
        if(country==null||t.parties().contains(b.target()))return false;
        if(b.player()==null)return country.name().equals(b.name());
        var person=country.members().get(b.player());
        return person!=null&&person.lastKnownName().equals(b.name());
    }
    static boolean eligible(MinecraftServer server,Proposal p,UUID nation,SiegeRecord s){
        if(!p.active()||!p.terms.pact().defense()||!p.terms.parties().contains(nation)
                ||nation.equals(s.defenderNation())||!p.terms.parties().contains(s.defenderNation())
                ||s.remainingTicks()<=0||!OpenTimeService.isOpen(server))return false;
        var sieges=SiegeSavedData.get(server);
        if(sieges.isNationSettlementProtected(nation))return false;
        if(s.individualAttacker())return true;
        var attacker=s.attackerNation();
        return !p.terms.parties().contains(attacker)&&!NationSavedData.get(server).isAllied(nation,attacker)
                &&!GovernanceSavedData.get(server).nonAggression(nation,attacker)&&!sieges.isPeaceTruceActive(nation,attacker);
    }
    static boolean joined(MinecraftServer server,UUID nation,SiegeRecord s){
        for(var p:GovernanceSavedData.get(server).proposals())
            if(nation!=null&&p.aid.getOrDefault(s.id(),Set.of()).contains(nation)&&eligible(server,p,nation,s))return true;
        return false;
    }
    static String join(MinecraftServer server,Proposal p,UUID nation,CompoundTag input){
        if(!input.hasUUID("Siege"))return "invalid";
        var s=SiegeSavedData.get(server).activeById(input.getUUID("Siege")).orElse(null);
        if(s==null||!p.aid.containsKey(s.id())||!eligible(server,p,nation,s))return "conflict";
        if(p.aid.computeIfAbsent(s.id(),x->new HashSet<>()).add(nation)){
            GovernanceSavedData.get(server).changed();
            broadcast(server,p,nation,s.defenderNation(),"pact.joined");
        }
        return "pact.accepted";
    }
    private static void broadcast(MinecraftServer server,Proposal p,UUID ally,UUID defender,String key){
        var nations=NationSavedData.get(server);
        for(var player:server.getPlayerList().getPlayers()){
            var n=nations.nationIdFor(player.getUUID()).orElse(null);
            if(n!=null&&p.terms.parties().contains(n))
                player.sendSystemMessage(MoveEarthMessage.info(GovernanceService.text(key,p.terms.title(),
                        nations.nation(defender).map(NationSavedData.Nation::name).orElse("?"),
                        nations.nation(ally).map(NationSavedData.Nation::name).orElse("?"))));
        }
    }
    public static void alert(MinecraftServer server,SiegeRecord siege){
        for(var p:GovernanceSavedData.get(server).proposals()){
            if(!p.active()||!p.terms.pact().defense()||!p.terms.parties().contains(siege.defenderNation()))continue;
            if(!siege.individualAttacker()&&p.terms.parties().contains(siege.attackerNation()))continue;
            if(p.aid.putIfAbsent(siege.id(),new HashSet<>())==null){
                GovernanceSavedData.get(server).changed();
                broadcast(server,p,siege.defenderNation(),siege.defenderNation(),"pact.alert");
            }
        }
    }
    static void view(MinecraftServer server,Proposal p,UUID nation,CompoundTag row){
        var nations=NationSavedData.get(server);
        var names=new ArrayList<String>();
        for(var id:p.terms.parties())names.add(nations.nation(id).map(NationSavedData.Nation::name).orElse("?"));
        row.putString("Parties",String.join(" · ",names));
        if(p.terms.pact().bounty()!=null)EconomyLedgerSavedData.get(server).rewards.detail(p.id,row);
        if(!p.active()||!p.terms.pact().defense())return;
        var list=new ListTag();
        for(var id:p.aid.keySet()){
            var s=SiegeSavedData.get(server).activeById(id).orElse(null);
            if(s==null)continue;
            var entry=new CompoundTag();entry.putUUID("Siege",id);
            entry.putString("Defender",nations.nation(s.defenderNation()).map(NationSavedData.Nation::name).orElse("?"));
            entry.putString("Place",s.corePos().toShortString());
            entry.putBoolean("Join",eligible(server,p,nation,s)&&!joined(server,nation,s));
            entry.putString("Allies",String.join(", ",p.aid.get(id).stream().filter(a->eligible(server,p,a,s))
                    .map(a->nations.nation(a).map(NationSavedData.Nation::name).orElse("?")).toList()));
            list.add(entry);
        }
        row.put("Calls",list);
    }
    static Terms remaining(Terms old,UUID departing){
        var ids=new ArrayList<>(old.parties());
        if(!ids.remove(departing)||ids.size()<2)return null;
        var pact=old.pact();
        boolean losesHost=old.host().equals(departing);
        var rules=losesHost?old.rules().stream().filter(r->r.subject()==GovernanceRule.Subject.BOTH
                &&r.scope()==GovernanceRule.Scope.EVERYWHERE&&(r.victim()==GovernanceRule.Victim.ANY
                ||r.victim()==GovernanceRule.Victim.COUNTERPARTY)).toList():old.rules();
        var next=new TreatyPact(ids.subList(2,ids.size()),pact.federation(),pact.defense(),0,0,losesHost?null:pact.bounty());
        if(rules.isEmpty()&&!next.defense()&&!next.federation()&&next.bounty()==null)return null;
        return new Terms(old.kind(),old.title(),old.text(),ids.getFirst(),ids.get(1),old.dimension(),
                losesHost?Set.of():old.district(),old.hostRestricted(),old.government(),rules,old.economy(),next);
    }
    static Proposal leave(MinecraftServer server,GovernanceSavedData data,Proposal p,UUID nation,long now,boolean paid){
        var next=remaining(p.terms,nation);
        long enacted=p.effectiveAt;
        p.leaving=nation;p.paidExit=paid;p.departureAt=now;p.effectiveAt=now;p.state=State.REPEALED;
        data.changed();GovernanceService.inform(server,p,next!=null?"member_left":paid?"buyout":"ended");
        if(next==null)return null;
        var approvals=new LinkedHashMap<>(p.approvals);approvals.remove(nation);
        var q=new Proposal(UUID.randomUUID(),p.author,p.id,Operation.AMEND,next,now,now,approvals);
        q.authorName=p.authorName;q.state=State.ACTIVE;q.effectiveAt=enacted;
        q.notices.putAll(p.notices);q.notices.remove(nation);
        p.aid.forEach((key,value)->{var copy=new HashSet<>(value);copy.remove(nation);q.aid.put(key,copy);});
        if(next.pact().bounty()!=null)EconomyLedgerSavedData.get(server).rewards.carry(p.id,q.id);
        data.add(q);return q;
    }
}
