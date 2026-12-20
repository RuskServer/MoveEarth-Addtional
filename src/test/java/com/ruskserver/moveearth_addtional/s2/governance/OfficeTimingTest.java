package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.LeadershipTerm.DAY;

class OfficeTimingTest {
    final UUID nation=UUID.randomUUID(),owner=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
    final Set<UUID> members=Set.of(owner,a,b);

    @Test void officeExtensionCountsFromInaugurationAndSurvivesSave(){
        var data=new GovernanceSavedData();
        data.found(nation,true);
        var term=new LeadershipTerm(owner,Government.DEMOCRACY,DAY);
        data.terms.put(nation,term);
        var rules=new OfficeTiming(12,6);
        var conditions=new Terms(Kind.OFFICE_TIMING,"OFFICE_TIMING","",nation,null,
                ResourceLocation.parse("minecraft:overworld"),Set.of(),false,Government.DEMOCRACY,List.of());
        var approval=new Approval(Government.DEMOCRACY,members);
        var p=new Proposal(UUID.randomUUID(),owner,null,Operation.ENACT,conditions,4*DAY,5*DAY,Map.of(nation,approval));
        p.timing=rules;
        data.add(p);
        approval.votes.put(owner,true);
        assertFalse(approved(approval.government,owner,approval.electorate,members,approval.votes));
        assertEquals(OfficeTiming.DEFAULT,term.timing);
        approval.votes.put(a,true);
        assertTrue(approved(approval.government,owner,approval.electorate,members,approval.votes));
        approval.ratified=true;
        OfficeTimingService.enact(data,p,4*DAY);
        var loaded=GovernanceSavedData.load(data.save(new CompoundTag(),null),null);
        var current=loaded.terms.get(nation);
        assertEquals(DAY,current.start);
        assertEquals(rules,current.timing);
        assertEquals(rules,OfficeTimingService.current(loaded,nation,Government.DEMOCRACY));
        assertEquals(OfficeTiming.DEFAULT,OfficeTimingService.current(loaded,nation,Government.MONARCHY));
        current.lastPresent=11*DAY;
        assertFalse(current.due(12*DAY-1));
        assertTrue(current.due(12*DAY));
    }

    @Test void shortenedTermStillAllowsFullElection(){
        var t=new LeadershipTerm(owner,Government.DEMOCRACY,0);
        t.timing=new OfficeTiming(2,7);
        assertTrue(t.due(4*DAY));
        t.begin(members,4*DAY,false);
        assertEquals(5*DAY,t.deadline);
        t.timing=new OfficeTiming(20,2);
        assertEquals(5*DAY,t.deadline);
    }

    @Test void absenceLimitsUseLastPresence(){
        var t=new LeadershipTerm(owner,Government.MONARCHY,124);
        t.timing=new OfficeTiming(7,1);
        t.heir=a;
        assertNull(t.successor(members,123+DAY,false));
        assertEquals(a,t.successor(members,124+DAY,false));
        var d=new LeadershipTerm(owner,Government.DEMOCRACY,124);
        d.timing=new OfficeTiming(14,5);
        assertFalse(d.due(123+5*DAY));
        assertTrue(d.due(124+5*DAY));
    }

    @Test void boundsAndLegacyDefaults(){
        assertThrows(IllegalArgumentException.class,()->new OfficeTiming(1,1));
        assertThrows(IllegalArgumentException.class,()->new OfficeTiming(31,1));
        assertThrows(IllegalArgumentException.class,()->new OfficeTiming(2,0));
        assertThrows(IllegalArgumentException.class,()->new OfficeTiming(2,31));
        assertThrows(IllegalArgumentException.class,()->OfficeTiming.read(new CompoundTag()));
        var tag=new LeadershipTerm(owner,Government.DEMOCRACY,0).save();
        tag.remove("Timing");
        assertEquals(new OfficeTiming(7,3),LeadershipTerm.load(tag).timing);
    }
}
