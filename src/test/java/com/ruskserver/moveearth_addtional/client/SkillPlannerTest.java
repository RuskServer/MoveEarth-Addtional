package com.ruskserver.moveearth_addtional.client;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.jobs.SkillCatalog.NODES;
import static org.junit.jupiter.api.Assertions.*;

class SkillPlannerTest {
    @Test void viewNeedsServerApprovalAndDoesNotSimulateMembers() {
        var view=new SkillPlanner();
        assertEquals("waiting",view.action(NODES.getFirst()));
        var tag=new CompoundTag();
        tag.putLong("Revision",1);
        tag.putInt("Level0",8);
        tag.putIntArray("Picks",new int[]{0});
        view.update(tag);
        assertEquals("planned",view.action(NODES.getFirst()));
        assertEquals("add",view.action(NODES.get(1)));
        assertEquals("needParent",view.action(NODES.get(2)));
        assertEquals("needSteam",view.action(NODES.get(6)));
        assertEquals("inactive",view.action(NODES.get(20)));
        assertEquals(1,view.remaining());
        tag.putInt("Next0",2);
        tag.putDouble("Current1",5);
        view.update(tag);
        assertEquals("restore",view.action(NODES.get(3)));
        assertEquals(-5,view.manual(NODES.get(3)));
        assertEquals(5,view.manual(NODES.get(0)));
    }
}
