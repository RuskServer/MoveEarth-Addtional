package com.ruskserver.moveearth_addtional.s2.governance;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

class DistrictPolicyTest {
    @Test void capIsRatifiedAndRoundTrips(){
        var r=new GovernanceRule(Trigger.DEPLOY,Subject.BOTH,Victim.ANY,Target.TURRET,Scope.DISTRICT,Action.LIMIT,17);
        var t=new GovernanceSavedData.Terms(GovernancePolicy.Kind.TREATY,"Test","",UUID.randomUUID(),UUID.randomUUID(),
                ResourceLocation.parse("minecraft:overworld"),Set.of(4L),false,GovernancePolicy.Government.MONARCHY,List.of(r));
        var saved=GovernanceSavedData.encode(t);
        assertEquals(t,GovernanceSavedData.terms(saved));
        saved.getList("Rules",10).getCompound(0).remove("Limit");
        assertThrows(IllegalArgumentException.class,()->GovernanceSavedData.terms(saved));
    }
    @Test void invalidGrantsAndCapsRejected(){
        for(int n:new int[]{-1,0,1000})
            assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.DEPLOY,Subject.HOST,Victim.ANY,Target.TURRET,Scope.DISTRICT,Action.LIMIT,n));
        assertFalse(permits(Trigger.USE,Target.STORAGE,Scope.EVERYWHERE,Action.PERMIT));
        assertFalse(permits(Trigger.ATTACK,Target.PLAYER,Scope.DISTRICT,Action.PERMIT));
        assertFalse(accepts(Trigger.ENTER,Target.STORAGE));
        assertFalse(accepts(Trigger.DEPLOY,Target.BLOCK));
    }
    @Test void equipmentNeverGrantsStorage(){
        var host=UUID.randomUUID();var guest=UUID.randomUUID();
        var use=new GovernanceRule(Trigger.USE,Subject.PARTNER,Victim.ANY,Target.EQUIPMENT,Scope.DISTRICT,Action.PERMIT);
        assertTrue(use.matches(host,guest,guest,null,Target.EQUIPMENT,true,true));
        assertFalse(use.matches(host,guest,guest,null,Target.STORAGE,true,true));
        assertFalse(use.matches(host,guest,guest,null,Target.EQUIPMENT,false,true));
        assertFalse(use.matches(host,guest,host,null,Target.EQUIPMENT,true,true));
    }
    @Test void onlyEntryCanOverrideBroadDenial(){
        assertTrue(TreatyAccess.wins(Trigger.ENTER,1,Scope.DISTRICT,false));
        assertFalse(TreatyAccess.wins(Trigger.ENTER,2,Scope.HOST_LAND,true));
        assertTrue(TreatyAccess.wins(Trigger.ENTER,2,Scope.DISTRICT,true));
        assertFalse(TreatyAccess.wins(Trigger.ENTER,3,Scope.DISTRICT,false));
        assertFalse(TreatyAccess.wins(Trigger.USE,1,Scope.DISTRICT,false));
    }
    @Test void onlySurplusRemovedNewestFirst(){
        var units=List.of("old","middle","new");
        assertEquals(List.of("new","middle"),DeploymentRegister.excess(units,1));
        assertTrue(DeploymentRegister.excess(units,4).isEmpty());
        assertEquals(units.reversed(),DeploymentRegister.excess(units,0));
    }
    @Test void skipCancelledOpeningAcrossRestart(){
        var db=new DeploymentRegister();
        long due=DeploymentRegister.due(db.window(4,true),true);
        assertTrue(db.window(4,false)<due);
        assertTrue(db.window(5,false)<due);
        assertTrue(db.window(6,true)<due);
        db=DeploymentRegister.load(db.save(new net.minecraft.nbt.CompoundTag(),null),null);
        assertTrue(db.window(6,true)<due);
        assertTrue(db.window(6,false)<due);
        assertTrue(db.window(7,true)<due);
        assertEquals(due,db.window(7,false));
    }
    @Test void closedRatificationCountsNextTwoOpenings(){
        var db=new DeploymentRegister();
        long due=DeploymentRegister.due(db.window(4,false),false);
        db.window(5,true);
        assertTrue(db.window(5,false)<due);
        assertTrue(db.window(6,true)<due);
        assertEquals(due,db.window(6,false));
    }
    @Test void actorFiltersAreTypedAndPersisted(){
        UUID actor=UUID.randomUUID();
        var filter=new Filter(actor,"","Citizen");
        assertEquals(filter,Filter.read(filter.save()));
        assertTrue(filter.matches(actor,"member"));
        assertFalse(filter.matches(UUID.randomUUID(),"member"));
        var role=new Filter(null,"member","Member");
        assertTrue(role.matches(actor,"member"));
        assertFalse(role.matches(actor,"owner"));
        assertThrows(IllegalArgumentException.class,()->new GovernanceRule(Trigger.DEPLOY,Subject.HOST,Victim.ANY,
                Target.TURRET,Scope.HOST_LAND,Action.DENY,0,role));
    }
}
