package com.ruskserver.moveearth_addtional.s2.governance;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;

class GovernancePolicyTest {
    private final UUID king=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID(),late=UUID.randomUUID();
    @Test void citizensCanOnlyIntroduceNewDomesticLawsInTheirOwnDemocracy(){
        for (var government : Government.values()) for (var kind : Kind.values()) for (var operation : Operation.values()) {
            assertEquals(government==Government.DEMOCRACY && kind==Kind.LAW && operation==Operation.ENACT,
                    citizenProposal(government, kind, operation, a, a));
            assertFalse(citizenProposal(government, kind, operation, a, b));
        }
    }
    private static long jst(String time){return java.time.ZonedDateTime.parse(time+"+09:00[Asia/Tokyo]").toInstant().toEpochMilli();}
    @Test void fourOpenHoursCrossTheDailyClosure(){
        assertEquals(jst("2026-11-22T20:30:00"),estimatedDeadline(jst("2026-11-21T20:30:00"),4L*60*60*20,true));
    }
    @Test void aClosedServerStartsTheEstimateAtItsNextOpening(){
        assertEquals(jst("2026-11-22T20:00:00"),estimatedDeadline(jst("2026-11-22T10:00:00"),60L*60*20,true));
    }
    @Test void exactClosingBoundaryDoesNotAddAnExtraDay(){
        assertEquals(jst("2026-11-22T23:00:00"),estimatedDeadline(jst("2026-11-22T19:00:00"),4L*60*60*20,true));
    }
    @Test void singleplayerClockNeverWaitsForTheScheduledOpening(){
        assertEquals(jst("2026-11-22T14:00:00"),estimatedDeadline(jst("2026-11-22T10:00:00"),4L*60*60*20,false));
    }
    @Test void monarchyRequiresItsCurrentLeaderEvenIfEveryOtherMemberAgrees(){
        var members=Set.of(king,a,b);
        assertFalse(approved(Government.MONARCHY,king,members,members,Map.of(a,true,b,true)));
        assertTrue(approved(Government.MONARCHY,king,members,members,Map.of(king,true)));
        assertTrue(rejected(Government.MONARCHY,king,members,members,Map.of(king,false)));
    }
    @Test void democracyRequiresMoreThanHalfOfAllSnapshotVoters(){
        var voters=Set.of(king,a,b);
        assertFalse(approved(Government.DEMOCRACY,king,voters,voters,Map.of(king,true)));
        assertTrue(approved(Government.DEMOCRACY,king,voters,voters,Map.of(king,true,a,true)));
        assertFalse(rejected(Government.DEMOCRACY,king,voters,voters,Map.of(b,false)));
        assertTrue(rejected(Government.DEMOCRACY,king,voters,voters,Map.of(a,false,b,false)));
    }
    @Test void evenTieCannotPassAndOppositionCanCloseAnImpossibleMajority(){
        var voters=Set.of(king,a);
        assertFalse(approved(Government.DEMOCRACY,king,voters,voters,Map.of(king,true,a,false)));
        assertTrue(rejected(Government.DEMOCRACY,king,voters,voters,Map.of(a,false)));
        assertTrue(approved(Government.DEMOCRACY,king,voters,voters,Map.of(king,true,a,true)));
    }
    @Test void joiningAfterProposalDoesNotGiveAnExtraVote(){
        var electorate=Set.of(king,a,b);var members=Set.of(king,a,b,late);
        assertFalse(canVote(Government.DEMOCRACY,late,king,electorate));
        assertFalse(approved(Government.DEMOCRACY,king,electorate,members,Map.of(king,true,late,true)));
    }
    @Test void LeavingDoesNotLowerTheMajorityOrKeepAnUnratifiedVote(){
        var electorate=Set.of(king,a,b);
        assertFalse(approved(Government.DEMOCRACY,king,electorate,Set.of(king),Map.of(king,true,a,true,b,true)));
    }
    @Test void governanceModeIsAnExplicitSnapshotNotInferredFromVotes(){
        var voters=Set.of(king,a,b);var votes=Map.of(king,true);
        assertTrue(approved(Government.MONARCHY,king,voters,voters,votes));
        assertFalse(approved(Government.DEMOCRACY,king,voters,voters,votes));
    }
    @Test void successorMustApproveInTheirOwnName(){
        var voters=Set.of(king,a);
        assertFalse(approved(Government.MONARCHY,a,voters,Set.of(a),Map.of(king,true)));
        assertTrue(canVote(Government.MONARCHY,a,a,voters));
        assertFalse(canVote(Government.MONARCHY,king,a,voters));
    }
    @Test void emptyAndNationlessVotesNeverProduceAnApproval(){
        assertFalse(approved(Government.DEMOCRACY,king,Set.of(),Set.of(),Map.of()));
        assertFalse(approved(Government.MONARCHY,king,Set.of(),Set.of(),Map.of(king,true)));
    }
}
