package com.ruskserver.moveearth_addtional.s2.governance;

import org.junit.jupiter.api.Test;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;
import static org.junit.jupiter.api.Assertions.*;

class GovernanceRuleTest {
    private final UUID host=UUID.randomUUID(),partner=UUID.randomUUID(),third=UUID.randomUUID();
    @Test void nonAggressionIsSymmetricAndDoesNotIncludeThirdParties(){
        var rule=GovernanceRule.defaults(GovernancePolicy.Kind.NON_AGGRESSION,false).getFirst();
        assertTrue(rule.fullNonAggression());
        for(var target:List.of(Target.PLAYER,Target.VEHICLE,Target.BLOCK,Target.RAIL)){
            assertTrue(rule.matches(host,partner,host,partner,target,false,false));
            assertTrue(rule.matches(host,partner,partner,host,target,false,false));
            assertFalse(rule.matches(host,partner,third,host,target,false,false));
            assertFalse(rule.matches(host,partner,host,third,target,false,false));
            assertFalse(rule.matches(host,partner,host,host,target,false,false));
        }
    }
    @Test void railGrantIsLimitedToTheSelectedHostDistrict(){
        var rule=GovernanceRule.defaults(GovernancePolicy.Kind.RAILWAY,false).getFirst();
        assertTrue(rule.matches(host,partner,partner,host,Target.RAIL,true,true));
        assertFalse(rule.matches(host,partner,partner,host,Target.BLOCK,true,true));
        assertFalse(rule.matches(host,partner,partner,host,Target.RAIL,true,false));
        assertFalse(rule.matches(host,partner,partner,host,Target.RAIL,false,true));
        assertFalse(rule.matches(host,partner,third,host,Target.RAIL,true,true));
    }
    @Test void domesticLawDoesNotControlForeignActors(){
        var rule=new GovernanceRule(Trigger.PLACE,Subject.HOST,Victim.ANY,Target.BLOCK,Scope.HOST_LAND,Action.DENY);
        assertTrue(rule.matches(host,null,host,host,Target.BLOCK,true,false));
        assertFalse(rule.matches(host,null,partner,host,Target.BLOCK,true,false));
        assertFalse(rule.matches(host,null,host,host,Target.BLOCK,false,false));
    }
    @Test void targetNationAndActorAreIndependentConditions(){
        var rule=new GovernanceRule(Trigger.ATTACK,Subject.PARTNER,Victim.HOST,Target.PLAYER,Scope.HOST_LAND,Action.DENY);
        assertTrue(rule.matches(host,partner,partner,host,Target.PLAYER,true,false));
        assertFalse(rule.matches(host,partner,host,partner,Target.PLAYER,true,false));
        assertFalse(rule.matches(host,partner,partner,partner,Target.PLAYER,true,false));
        assertFalse(rule.matches(host,partner,partner,host,Target.VEHICLE,true,false));
    }
    @Test void blockConditionIncludesRailButRailConditionDoesNotIncludeContainers(){
        var rule=new GovernanceRule(Trigger.BREAK,Subject.HOST,Victim.ANY,Target.BLOCK,Scope.EVERYWHERE,Action.DENY);
        assertTrue(rule.matches(host,null,host,null,Target.RAIL,false,false));
    }
    @Test void invalidPrivilegesCannotBeConstructed(){
        assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.ATTACK,Subject.BOTH,Victim.ANY,Target.RAIL,Scope.DISTRICT,Action.ALLOW_RAIL));
        assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.PLACE,Subject.PARTNER,Victim.ANY,Target.BLOCK,Scope.DISTRICT,Action.ALLOW_RAIL));
        assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.PLACE,Subject.PARTNER,Victim.ANY,Target.RAIL,Scope.EVERYWHERE,Action.ALLOW_RAIL));
        assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.BREAK,Subject.HOST,Victim.PARTNER,Target.BLOCK,Scope.HOST_LAND,Action.DENY));
        assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.PLACE,Subject.HOST,Victim.ANY,Target.PLAYER,Scope.HOST_LAND,Action.DENY));
    }
    @Test void legacyRailProgramKeepsBothPermitsAndHostRestrictions(){
        var program=GovernanceRule.defaults(GovernancePolicy.Kind.RAILWAY,true);
        assertEquals(4,program.size());
        assertEquals(2,program.stream().filter(r->r.action()==Action.DENY&&r.subject()==Subject.HOST).count());
        assertEquals(2,program.stream().filter(r->r.action()==Action.ALLOW_RAIL&&r.subject()==Subject.PARTNER).count());
    }
    @Test void partialProtectionDoesNotPretendToBeAnUnlimitedTruce(){
        for(var rule:List.of(new GovernanceRule(Trigger.ATTACK,Subject.BOTH,Victim.COUNTERPARTY,Target.PLAYER,Scope.EVERYWHERE,Action.DENY),
                new GovernanceRule(Trigger.ATTACK,Subject.BOTH,Victim.COUNTERPARTY,Target.ALL,Scope.DISTRICT,Action.DENY)))assertFalse(rule.fullNonAggression());
    }
}
