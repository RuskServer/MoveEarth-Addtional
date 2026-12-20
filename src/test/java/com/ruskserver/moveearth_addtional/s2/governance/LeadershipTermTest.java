package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Government.*;
import static com.ruskserver.moveearth_addtional.s2.governance.LeadershipTerm.*;

class LeadershipTermTest {
    final UUID head=UUID.randomUUID(), a=UUID.randomUUID(), b=UUID.randomUUID(), late=UUID.randomUUID();
    final Set<UUID> members=new LinkedHashSet<>(List.of(head,a,b));
    final LeadershipTerm term=new LeadershipTerm(head,DEMOCRACY,0);

    @Test void ordinaryAndEarlyDates(){
        assertFalse(term.due(ABSENCE-1));
        assertTrue(term.due(ABSENCE));
        term.lastPresent=6*DAY;
        assertFalse(term.due(6*DAY-1));
        assertTrue(term.due(6*DAY));
        term.begin(members,6*DAY,false);
        assertEquals(TERM,term.deadline);
        assertFalse(term.due(TERM));
    }
    @Test void onlyStartingMembersBeforeDeadline(){
        term.begin(members,0,false);
        members.add(late);
        assertFalse(term.cast(term.ballot,late,a,members,0));
        assertFalse(term.cast(term.ballot,a,late,members,0));
        assertFalse(term.cast(UUID.randomUUID(),a,b,members,0));
        assertFalse(term.cast(term.ballot,a,b,members,DAY));
        assertTrue(term.cast(term.ballot,a,b,members,DAY-1));
        assertEquals(b,term.winner(members));
        members.remove(b);
        assertEquals(head,term.winner(members));
    }
    @Test void changesReplaceAndDepartedVotesDisappear(){
        term.begin(members,0,false);
        term.cast(term.ballot,a,b,members,0);
        term.cast(term.ballot,a,a,members,0);
        assertEquals(Map.of(a,1),term.totals(members));
        term.cast(term.ballot,b,head,members,0);
        assertEquals(head,term.winner(members));
        members.remove(b);
        assertEquals(a,term.winner(members));
    }
    @Test void byElectionSurvivesRestart(){
        term.begin(members,1,true);
        assertFalse(term.cast(term.ballot,a,head,members,3));
        assertEquals(head,term.winner(members));
        term.cast(term.ballot,a,b,members,3);
        term.cast(term.ballot,b,a,members,3);
        var loaded=LeadershipTerm.load(term.save());
        assertEquals(term.ballot,loaded.ballot);
        assertEquals(term.deadline,loaded.deadline);
        assertTrue(loaded.replacement);
        assertEquals(a,loaded.winner(members));
        assertEquals(term.votes,loaded.votes);
    }
    @Test void inheritanceRequiresAbsenceMembershipAndPeace(){
        var royal=new LeadershipTerm(head,MONARCHY,13);
        assertNull(royal.successor(members,13+ABSENCE,false));
        royal.heir=a;
        assertNull(royal.successor(members,12+ABSENCE,false));
        assertNull(royal.successor(members,13+ABSENCE,true));
        assertEquals(a,royal.successor(members,13+ABSENCE,false));
        members.remove(a);
        assertNull(royal.successor(members,13+ABSENCE,false));
    }
    @Test void monarchyNeverVotes(){
        var royal=new LeadershipTerm(head,MONARCHY,123);
        royal.heir=a;
        royal.begin(members,DAY,false);
        assertNull(royal.ballot);
        assertFalse(royal.due(TERM*2));
        assertEquals(a,LeadershipTerm.load(royal.save()).heir);
    }
}
