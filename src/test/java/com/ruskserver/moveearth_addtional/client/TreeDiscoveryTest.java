package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.s2.technology.TechnologyCatalog;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyPackets;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static com.ruskserver.moveearth_addtional.jobs.SkillCatalog.NODES;
import static org.junit.jupiter.api.Assertions.*;

class TreeDiscoveryTest {
    @Test void revealOneSkillStepAndRetractOnReset() {
        var view=new SkillPlanner();
        assertEquals(18,NODES.stream().filter(view::visible).count());
        var data=new CompoundTag();
        data.putIntArray("Picks",new int[]{0});
        view.update(data);
        assertTrue(view.visible(NODES.get(0)));
        assertTrue(view.visible(NODES.get(1)));
        assertFalse(view.visible(NODES.get(2)));
        assertEquals(0,view.entry(0).id());
        data.putIntArray("Picks",new int[]{0,1,2});
        view.update(data);
        assertTrue(view.visible(NODES.get(6)));
        assertFalse(view.visible(NODES.get(7)));
        assertTrue(view.visible(view.entry(0)));
        view.update(new CompoundTag());
        assertFalse(view.visible(NODES.get(1)));
        assertEquals(0,view.entry(0).id());
    }

    @Test void openingAJobUsesItsOwnHistoryAndNeverAnUndiscoveredNode() {
        var view=new SkillPlanner();
        var data=new CompoundTag();
        data.putIntArray("Picks",new int[]{100,101,83});
        view.update(data);
        assertEquals(101,view.entry(5).id());
        assertEquals(83,view.entry(4).id());
        assertEquals(0,view.entry(0).id());
        data.putInt("Next5",103);
        view.update(data);
        assertEquals(102,view.entry(5).id());
        view.update(new CompoundTag());
        assertEquals(100,view.entry(5).id());
    }

    @Test void progressIncludesUndiscoveredQuestsAndIgnoresRetiredIds() {
        var view = new TechnologyView();
        view.accept(new TechnologyPackets.Snapshot(Set.of("stone_axe", "retired"), 0));
        assertEquals(1, view.current().done());
        assertEquals(1, view.overall().done());
        assertEquals(TechnologyCatalog.QUESTS.size(), view.overall().total());
        assertEquals(TechnologyCatalog.QUESTS.stream().filter(q -> q.age().ordinal() == 0).count(), view.current().total());
        assertEquals("5/10  50%", new TechnologyView.Progress(5,10).summary());
        assertEquals("—", new TechnologyView.Progress(0,0).summary());
    }

    @Test void technologyNeedsEveryParentAndAnOpenAge() {
        var view=new TechnologyView();
        view.accept(new TechnologyPackets.Snapshot(Set.of(),-1));
        assertTrue(visible(view,"stone_axe"));
        assertFalse(visible(view,"stone_wood"));
        assertFalse(visible(view,"steam_boiler"));
        view.accept(new TechnologyPackets.Snapshot(Set.of("stone_axe","stone_gravel"),-1));
        assertTrue(visible(view,"stone_wood"));
        assertFalse(visible(view,"stone_table"));
        assertFalse(visible(view,"stone_tin"));
        view.accept(new TechnologyPackets.Snapshot(Set.of("stone_gravel","stone_pan","stone_boiler"),-1));
        assertTrue(visible(view,"stone_tin"));
        assertTrue(visible(view,"steam_boiler"));
        assertFalse(visible(view,"steam_fire"));
    }
    @Test void goalIsVisibleBeforeItsStepsButOnlyInAnUnlockedAge() {
        var view=new TechnologyView();
        var goal=TechnologyCatalog.QUESTS.stream().filter(q->q.id().equals("stone_boiler")).findFirst().orElseThrow();
        view.accept(new TechnologyPackets.Snapshot(Set.of(),-1));
        assertTrue(view.visible(goal));
        assertFalse(view.showSteps(goal));
        assertFalse(visible(view,"stone_frame"));
        assertFalse(visible(view,"steam_electric"));
        view.accept(new TechnologyPackets.Snapshot(Set.of("stone_frame","stone_brick"),-1));
        assertTrue(view.showSteps(goal));
        view.accept(new TechnologyPackets.Snapshot(Set.of("stone_boiler"),-1));
        assertTrue(visible(view,"steam_electric"));
        assertFalse(visible(view,"steam_turbine"));
    }

    private boolean visible(TechnologyView view,String id) {
        return view.visible(TechnologyCatalog.QUESTS.stream().filter(q->q.id().equals(id)).findFirst().orElseThrow());
    }
}
