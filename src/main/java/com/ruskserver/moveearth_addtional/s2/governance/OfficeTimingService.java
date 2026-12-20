package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;

final class OfficeTimingService {
    private OfficeTimingService() {}

    static Proposal pending(GovernanceSavedData data, UUID id) {
        return data.proposals().stream().filter(p -> p.pending() && p.terms.kind()==Kind.OFFICE_TIMING
                && p.terms.host().equals(id)).findFirst().orElse(null);
    }

    private static Proposal active(GovernanceSavedData data, UUID id, Government mode) {
        return data.proposals().stream().filter(p -> p.active() && p.terms.kind()==Kind.OFFICE_TIMING
                && p.terms.host().equals(id) && p.terms.government()==mode).findFirst().orElse(null);
    }

    static OfficeTiming current(GovernanceSavedData data, UUID id, Government mode) {
        Proposal p=active(data,id,mode);
        return p==null ? OfficeTiming.DEFAULT : p.timing;
    }

    static String submit(ServerPlayer actor, NationSavedData.Nation n, GovernanceSavedData data,
                         LeadershipTerm term, CompoundTag input, long now) {
        boolean monarchy=term.mode==Government.MONARCHY;
        UUID author=actor.getUUID();
        if (monarchy ? !author.equals(n.ownerId()) :
                !NationSavedData.get(actor.server).can(author,S2Permission.MANAGE_DIPLOMACY)) return "representative";
        if (ReformService.locked(actor.server,n.id())) return "siege";
        if (!term.mode.name().equals(input.getString("Mode")) || term.ballot!=null ||
                pending(data,n.id())!=null || ReformService.pending(data,n.id())!=null) return "conflict";
        OfficeTiming proposed;
        try {
            proposed=OfficeTiming.read(input);
            if (!OfficeTiming.read(input.getCompound("Previous")).equals(term.timing)) return "conflict";
        } catch (IllegalArgumentException invalid) { return "invalid"; }
        if (proposed.equals(term.timing) || (monarchy && proposed.termDays()!=term.timing.termDays())) return "invalid";
        if (data.proposals().stream().filter(Proposal::pending)
                .filter(p->p.terms.parties().contains(n.id())).count()>=MAX_OPEN) return "limit";
        var old=active(data,n.id(),term.mode);
        var terms=new Terms(Kind.OFFICE_TIMING,"OFFICE_TIMING","",n.id(),null,actor.level().dimension().location(),
                Set.of(),false,term.mode,List.of());
        var approval=new Approval(term.mode,n.members().keySet());
        var p=new Proposal(UUID.randomUUID(),author,old==null?null:old.id,
                old==null?Operation.ENACT:Operation.AMEND,terms,now,now+GovernanceService.VOTING_TICKS,
                Map.of(n.id(),approval));
        p.authorName=actor.getScoreboardName();
        p.timing=proposed;
        data.add(p);
        if (monarchy) {
            approval.votes.put(author,true);
            approval.ratified=true;
            enact(data,p,now);
            GovernanceService.inform(actor.server,p,"enacted");
            return "enacted";
        }
        GovernanceService.inform(actor.server,p,"proposed");
        return "proposed";
    }

    static void enact(GovernanceSavedData data,Proposal p,long now) {
        if (p.replaces!=null) data.find(p.replaces).state=State.SUPERSEDED;
        p.state=State.ACTIVE;
        p.effectiveAt=now;
        var term=data.terms.get(p.terms.host());
        if (term!=null && term.mode==p.terms.government()) term.timing=p.timing;
        data.changed();
    }

    static void view(CompoundTag tag,GovernanceSavedData data,UUID id,UUID actor,Set<UUID> members,long now) {
        var p=pending(data,id);
        if(p==null)return;
        var a=p.approvals.get(id);
        tag.putUUID("TimingVote",p.id);
        tag.put("ProposedTiming",p.timing.save());
        tag.putLong("TimingLeft",Math.max(0,p.deadline-now));
        tag.putInt("TimingRequired",a.electorate.size()/2+1);
        tag.putInt("TimingFor",(int)a.votes.entrySet().stream()
                .filter(v->v.getValue()&&members.contains(v.getKey())).count());
        tag.putBoolean("TimingEligible",a.electorate.contains(actor)&&p.state==State.VOTING&&now<p.deadline);
        if(a.votes.containsKey(actor))tag.putString("TimingMine",a.votes.get(actor)?"yes":"no");
    }
}
