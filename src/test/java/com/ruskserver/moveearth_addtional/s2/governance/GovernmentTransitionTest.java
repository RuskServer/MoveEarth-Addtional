package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.s2.governance.LeadershipTerm.DAY;

class GovernmentTransitionTest {
    final UUID king=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
    final Set<UUID> members=Set.of(king,a,b);

    @Test void scheduleAndCooldown() {
        assertEquals(12*3600*20,GovernmentTransition.DURATION);
        assertEquals(28*3600*20,GovernmentTransition.COOLDOWN);
        var t=new GovernmentTransition(null);
        t.last=234;
        t.advance(234+2*DAY-1,false,king,members);
        assertNull(t.election);
        t.advance(234+2*DAY,false,king,members);
        assertEquals(DAY,t.remaining());
        assertTrue(t.election.candidate(king));
        assertEquals(234+3*DAY,t.election.deadline);
    }
    @Test void siegePausesBothClocksAcrossRestarts() {
        var t=new GovernmentTransition(null);
        t.advance(DAY,true,king,members);
        assertEquals(3*DAY,t.remaining());
        t.advance(3*DAY,false,king,members);
        var ballot=t.election.ballot;
        assertTrue(t.election.cast(ballot,king,a,members,3*DAY));
        t=GovernmentTransition.load(t.save());
        t.advance(5*DAY,true,king,members);
        assertEquals(DAY,t.remaining());
        assertEquals(6*DAY,t.election.deadline);
        assertEquals(ballot,t.election.ballot);
        t.advance(6*DAY,false,king,members);
        assertEquals(0,t.remaining());
        assertEquals(a,t.winner(king,members));
        assertFalse(t.election.cast(ballot,b,b,members,6*DAY));
    }
    @Test void nomineeIsBoundAndCannotBeReplacedOnDeparture(){
        var t=GovernmentTransition.load(new GovernmentTransition(b).save());
        t.advance(3*DAY,false,king,members);
        assertNull(t.election);
        assertEquals(b,t.winner(king,members));
        assertNull(t.winner(king,Set.of(king,a)));
    }
    @Test void soloOrNoValidVotesRetainCurrentLeader(){
        var t=new GovernmentTransition(null);
        t.advance(2*DAY,false,king,Set.of(king));
        assertNull(t.election.ballot);
        assertEquals(king,t.winner(king,Set.of(king)));
        var contested=new GovernmentTransition(null);
        contested.advance(2*DAY,false,king,members);
        assertEquals(a,contested.winner(a,members));
    }

    @Test void savedProposalRetainsApprovedModeAndElection(){
        var data=new GovernanceSavedData();
        var terms=new Terms(Kind.GOVERNMENT,"DEMOCRACY","",king,null,
                net.minecraft.resources.ResourceLocation.parse("minecraft:overworld"),Set.of(),false,Government.DEMOCRACY,List.of());
        var approval=new Approval(Government.MONARCHY,members);
        approval.ratified=true;
        var p=new Proposal(UUID.randomUUID(),king,null,Operation.ENACT,terms,0,DAY,Map.of(king,approval));
        p.change=new GovernmentTransition(null);
        p.state=State.TRANSITION;
        p.change.advance(2*DAY,false,king,members);
        p.change.election.cast(p.change.election.ballot,a,b,members,2*DAY);
        data.add(p);
        var loaded=GovernanceSavedData.load(data.save(new net.minecraft.nbt.CompoundTag(),null),null);
        var restored=ReformService.pending(loaded,king);
        assertNotNull(restored);
        assertEquals(Government.MONARCHY,loaded.government(king));
        assertTrue(restored.approvals.get(king).ratified);
        assertEquals(b,restored.change.winner(king,members));
        assertEquals(DAY,restored.change.remaining());
        restored.state=State.ACTIVE;
        restored.effectiveAt=3*DAY;
        assertEquals(7*DAY,ReformService.cooldown(loaded,king,3*DAY));
        assertEquals(1,ReformService.cooldown(loaded,king,10*DAY-1));
        assertEquals(0,ReformService.cooldown(loaded,king,10*DAY));
    }
}
