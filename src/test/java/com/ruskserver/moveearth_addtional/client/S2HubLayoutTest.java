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
            Rect previous = null;
            for (int i = 0; i < S2HubNavigation.Section.values().length; i++) {
                Rect row = S2HubLayout.navigationItem(layout, i, S2HubNavigation.Section.values().length);
                assertTrue(row.x() >= layout.sections().x() && row.right() <= layout.sections().right());
                assertTrue(row.y() >= layout.sections().y() && row.bottom() <= layout.sections().bottom());
                assertFalse(overlaps(row, layout.content()));
                assertFalse(overlaps(row, layout.subpages()));
                if (previous != null) assertFalse(overlaps(row, previous));
                previous = row;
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
