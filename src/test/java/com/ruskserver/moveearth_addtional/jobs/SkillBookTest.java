package com.ruskserver.moveearth_addtional.jobs;

import java.util.*;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.jobs.SkillSharing.HOUR;

class SkillBookTest {
    @Test void idsAndPrerequisitesAreLocal() {
        assertEquals(172,SkillCatalog.NODES.size());
        for(var node:SkillCatalog.NODES) {
            if(node.parent()<0) continue;
            assertTrue(node.parent()<node.id());
            assertEquals(node.job(),SkillCatalog.NODES.get(node.parent()).job());
        }
        assertEquals(8,SkillCatalog.budget(50));
    }
    @Test void pointsSteamAndReturnHistoryAreEnforcedAcrossSaves() {
        var b=new SkillBook();
        assertFalse(b.learn(1,50,0,true));
        assertFalse(b.learn(0,50,1,true));
        assertTrue(b.learn(0,1,0,false));
        assertFalse(b.learn(0,50,0,false));
        assertFalse(b.learn(0,7,1,false));
        assertTrue(b.learn(0,8,1,false));
        assertTrue(b.learn(0,15,2,false));
        assertFalse(b.learn(0,40,6,false));
        assertTrue(b.learn(0,40,6,true));
        b.leave();
        var tag=new CompoundTag();
        b.save(tag);
        var copy=new SkillBook();
        copy.load(tag,0);
        assertEquals(20,copy.resume(40));
        assertEquals(20,copy.resume(20));
        BitSet nodes=new BitSet();
        copy.collect(nodes);
        assertEquals(2,nodes.cardinality());
        assertFalse(copy.learn(0,20,3,true));
        assertTrue(copy.learn(0,20,2,true));
        assertFalse(copy.learn(0,20,6,true));
        assertTrue(copy.learn(0,22,6,true));
    }
    @Test void strongestTwoContributionsAndPersistence() {
        var s=new SkillSharing();
        var nation=UUID.randomUUID();
        BitSet a=new BitSet(), b=new BitSet();
        a.set(0,3); b.set(0,2);
        s.member(nation,a); s.member(nation,b); s.member(nation,b);
        assertTrue(s.reconcile(0));
        assertEquals(14.3,s.get(nation,0).target(),.0001);
        s.member(nation,b); s.member(nation,a);
        assertFalse(s.reconcile(4*HOUR));
        assertEquals(14.3*.15,s.get(nation,0).current(4*HOUR),.0001);
        var tag=new CompoundTag();
        s.save(tag);
        var restored=new SkillSharing();
        restored.load(tag);
        assertEquals(14.3,restored.get(nation,0).current(16*HOUR),.0001);
        restored.reconcile(16*HOUR);
        assertEquals(14.3*.7,restored.get(nation,0).current(20*HOUR),.0001);
        assertEquals(0,restored.get(nation,0).current(36*HOUR));
    }
    @Test void capAndPrivateSkills() {
        var s=new SkillSharing();
        var nation=UUID.randomUUID();
        var bits=new BitSet(); bits.set(0,3); bits.set(20);
        for(int i=0;i<20;i++) s.member(nation,bits);
        s.reconcile(0);
        assertEquals(14.95,s.get(nation,0).target(),.001);
        assertNull(s.get(nation,6));
    }
    @Test void addingAndRemovingANodeDoesNotRestartEarlierAdoption() {
        var s=new SkillSharing();
        var nation=UUID.randomUUID();
        var bits=new BitSet(); bits.set(0);
        s.member(nation,bits); s.reconcile(0);
        bits.set(1);
        s.member(nation,bits); s.reconcile(8*HOUR);
        assertEquals(3.25*(.80+.15),s.get(nation,0).current(12*HOUR),1e-6);
        bits.clear(1);
        s.member(nation,bits); s.reconcile(12*HOUR);
        assertEquals(3.25*.95,s.get(nation,0).current(12*HOUR),1e-6);
        assertEquals(3.25,s.get(nation,0).current(16*HOUR),1e-6);
        s.reconcile(16*HOUR);
        assertEquals(3.25*.7,s.get(nation,0).current(20*HOUR),1e-6);
    }
}
