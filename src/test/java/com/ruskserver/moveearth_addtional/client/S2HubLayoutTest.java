package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class S2HubLayoutTest {
    @Test
    void compactAndNormalLayoutsRemainInsidePanel() {
        assertLayout(S2HubLayout.calculate(320, 240, true));
        assertLayout(S2HubLayout.calculate(320, 180, true));
        assertLayout(S2HubLayout.calculate(1280, 720, true));
        assertLayout(S2HubLayout.calculate(1280, 720, false));
    }

    @Test
    void allSidebarTargetsFitWithoutIntersectingContentOrEachOther() {
        for (int[] size : new int[][]{{320,180},{640,360},{854,480},{1280,720}}) {
            var layout = S2HubLayout.calculate(size[0], size[1], true);
            for (boolean tech : new boolean[]{false,true}) {
                var rail = new S2HubLayout.Sidebar(layout.sections(),tech);
                int bottom = layout.sections().y();
                for (var section : S2HubNavigation.Section.values()) {
                    if (tech && section == S2HubNavigation.Section.DIPLOMACY) {
                        Rect button = rail.technologyButton();
                        assertTrue(button.y()>=bottom);
                        bottom = button.bottom();
                    }
                    for (var group : S2HubLayout.Group.values()) if (group.first == section) {
                        Rect heading = rail.heading(group);
                        assertTrue(heading.y()>=bottom);
                        if (size[0]>=854) assertTrue(heading.height()>=14);
                        bottom = heading.bottom();
                    }
                    Rect row = rail.section(section);
                    assertTrue(row.x() >= layout.sections().x() && row.right() <= layout.sections().right());
                    assertTrue(row.y() >= bottom && row.bottom() <= layout.sections().bottom());
                    assertFalse(overlaps(row, layout.content()));
                    assertFalse(overlaps(row, layout.subpages()));
                    bottom = row.bottom();
                }
            }
        }
        assertTrue(S2HubLayout.calculate(1280,720,true).sections().width() > 100);
        assertTrue(S2HubLayout.calculate(320,240,true).sections().width() <= 40);
    }

    private static void assertLayout(S2HubLayout.Layout layout) {
        Rect panel = layout.panel();
        for (Rect child : new Rect[]{layout.sections(), layout.content()}) {
            assertTrue(child.x() >= panel.x() && child.right() <= panel.right());
            assertTrue(child.y() >= panel.y() && child.bottom() <= panel.bottom());
        }
        assertFalse(overlaps(layout.sections(), layout.content()));
        if (layout.subpages().width() > 0) {
            assertFalse(overlaps(layout.subpages(), layout.content()));
        }
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() && a.right() > b.x() && a.y() < b.bottom() && a.bottom() > b.y();
    }
}
