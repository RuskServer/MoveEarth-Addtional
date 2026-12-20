package com.ruskserver.moveearth_addtional.jobs;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.jobs.SkillCatalog.*;

class JobExpansionTest {
    @Test void oldIdsAndActionsRemainSeparate() {
        assertEquals(List.of("miner","gunsmith","farmer","lumberjack","crafter","hunter","soldier","bureaucrat"),
                JOBS.stream().map(id->id.getPath()).toList());
        for(int i=0;i<160;i++) assertEquals(i/20,actionJob(i));
        for(int i=0;i<8;i++) assertEquals(i,actionJob(RESET_BASE+i));
        for(int invalid:new int[]{-1,172,RESET_BASE-1,RESET_BASE+8,Integer.MAX_VALUE}) assertEquals(-1,actionJob(invalid));
        for(int i=121;i<140;i++) assertFalse(new SkillBook().learn(i/20,50,i,true));
    }

    @Test void militarySpecialtiesExcludeEachOtherOnly() {
        int branch=specialization(NODES.get(124));
        assertTrue(branch>=0);
        assertFalse(conflicts(NODES.get(125),branch));
        assertFalse(conflicts(NODES.get(120),branch));
        assertFalse(conflicts(NODES.get(140),branch));
        for(int i:new int[]{128,132,136}) assertTrue(conflicts(NODES.get(i),branch));
        var country=UUID.randomUUID();
        var share=new SkillSharing();
        var nodes=new BitSet();
        nodes.set(120,140);
        share.member(country,nodes);
        share.reconcile(0);
        for(int i=120;i<140;i++) {
            assertEquals(Scope.SELF,NODES.get(i).scope());
            assertNull(share.get(country,NODES.get(i).branch()));
        }
    }

    @Test void twoSlotsAndOldBookSurviveNewJobRoundTrip() {
        var person=UUID.randomUUID();
        var data=new JobProgressSavedData();
        assertEquals(JobProgressSavedData.JoinResult.JOINED,data.join(person,job(0)));
        assertEquals(JobProgressSavedData.JoinResult.JOINED,data.join(person,job(SOLDIER)));
        assertEquals(JobProgressSavedData.JoinResult.LIMIT_REACHED,data.join(person,job(BUREAUCRAT)));
        var nbt=data.save(new CompoundTag(),null);
        var progress=nbt.getCompound("Players").getCompound(person.toString()).getCompound("Progress");
        var old=progress.getCompound(job(0).toString());
        old.putInt("Level",15);
        old.putIntArray("SkillOrder",new int[]{0,1,2});
        old.putInt("Retained",3);
        old.putDouble("TotalXp",4200);
        progress.getCompound(job(SOLDIER).toString()).putInt("Level",22);
        data=JobProgressSavedData.load(nbt,null);
        assertTrue(data.leave(person,job(SOLDIER)));
        data=JobProgressSavedData.load(data.save(new CompoundTag(),null),null);
        assertEquals(JobProgressSavedData.JoinResult.JOINED,data.join(person,job(SOLDIER)));
        assertEquals(11,data.snapshot(person).progress(job(SOLDIER)).level());
        assertEquals(4200,data.snapshot(person).progress(job(0)).totalXp());
        assertTrue(data.learned(person,2));
    }
}
