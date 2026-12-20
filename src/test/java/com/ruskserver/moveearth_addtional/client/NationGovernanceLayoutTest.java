package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NationGovernanceLayoutTest {
    @Test
    void choicesAndActionsFitAtCommonGuiScales() {
        for (int[] size : new int[][]{{320, 240}, {640, 360}, {1280, 720}, {1920, 1080}}) {
            var layout = NationGovernanceLayout.calculate(size[0], size[1]);
            var p = layout.panel();
            assertTrue(p.x() >= 0 && p.y() >= 0 && p.right() <= size[0] && p.bottom() <= size[1]);
            for (Rect rect : new Rect[]{layout.list(), layout.back(), layout.refresh(), layout.confirm()}) {
                assertTrue(rect.x() >= p.x() && rect.y() >= p.y() && rect.right() <= p.right() && rect.bottom() <= p.bottom());
            }
            assertTrue(layout.list().bottom() < layout.back().y());
            assertTrue(layout.back().right() < layout.refresh().x());
            assertTrue(layout.refresh().right() < layout.confirm().x());
            assertTrue(layout.list().height() >= 46);
        }
    }
    @Test
    void successionStaysClearOfRoleAndKickButtons() {
        for (int width : new int[]{230,320,399,400,520,900}) {
            Rect content = new Rect(10,20,width,120);
            if (NationGovernanceLayout.compactSuccession(content)) {
                Rect footer = NationGovernanceLayout.successionFooter(content);
                assertEquals(content.bottom(),footer.bottom());
                assertTrue(footer.y() > content.y()+30);
            } else {
                Rect row = new Rect(content.x(),content.y()+30,width-8,38);
                Rect action = NationGovernanceLayout.successionRow(row);
                assertTrue(action.x() >= row.x()+150);
                assertTrue(action.right() < row.right()-132);
                assertTrue(action.bottom() <= row.bottom());
            }
        }
    }
}
