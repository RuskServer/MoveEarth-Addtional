package com.ruskserver.moveearth_addtional.jobs;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.jobs.SkillSharing.HOUR;

class AdministrationTest {
    @Test void leaderChangesDoNotAddOrEraseSharedPoints() {
        var base=Administration.limits(b->0,b->0);
        assertEquals(new Administration.Limits(5,2,1,3,0,0),base);
        var full=Administration.limits(b->100,b->100);
        assertEquals(new Administration.Limits(20,10,9,15,15,20),full);
        assertEquals(85,full.charge(100));
        assertEquals(1,full.charge(1));
        assertTrue(full.charge(Long.MAX_VALUE)>0);
        assertEquals(8,Administration.limits(b->3,b->2.99).population());
        assertEquals(7,Administration.limits(b->0,b->2.99).population());
    }

    @Test void eachPathCanBeLearnedIndependentlyAndRestored() {
        int[] max={15,8,15,20,12};
        for(int i=0;i<5;i++){
            var book=new SkillBook();
            int first=140+4*i;
            assertFalse(book.learn(7,50,first+1,true));
            for(int j=0;j<4;j++) assertTrue(book.learn(7,22,first+j,false));
            var tag=new CompoundTag();
            book.save(tag);
            var copy=new SkillBook();
            copy.load(tag,7);
            var bits=new BitSet();
            copy.collect(bits);
            assertEquals(max[i],SkillCatalog.magnitude(46+i,bits));
        }
    }

    @Test void industrySpeedsNewContributionsOnlyAndPersists() {
        var sharing=new SkillSharing();
        var id=UUID.randomUUID();
        var bits=new BitSet();
        bits.set(0);
        bits.set(152);
        sharing.member(id,bits);
        sharing.reconcile(0,k->20);
        var saved=new CompoundTag();
        sharing.save(saved);
        var restored=new SkillSharing();
        restored.load(saved);
        assertEquals(48*HOUR/3,restored.get(id,49).remaining(0));
        assertEquals(40*HOUR/3,restored.get(id,0).remaining(0));
        assertEquals(3.25,restored.get(id,0).current(14*HOUR),1e-8);
        restored.reconcile(16*HOUR,k->20);
        assertEquals(20*HOUR,restored.get(id,0).remaining(16*HOUR));
    }
}
