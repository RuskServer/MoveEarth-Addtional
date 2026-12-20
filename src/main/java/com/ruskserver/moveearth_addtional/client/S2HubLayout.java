package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.S2HubNavigation.Section;

/** Shared drawing/input geometry for the nation dashboard and its compact navigation rail. */
final class S2HubLayout {
    private static final int MAX_WIDTH = 900;
    private static final int MAX_HEIGHT = 490;

    private S2HubLayout() { }

    static Layout calculate(int screenWidth, int screenHeight, boolean hasSubpages) {
        int panelWidth = Math.min(Math.max(1, screenWidth - 4),
                Math.min(MAX_WIDTH, Math.max(240, screenWidth - 20)));
        int room = HubTabLayout.maxPanelHeight(screenHeight);
        int panelHeight = Math.min(room, Math.min(MAX_HEIGHT, Math.max(160, room)));
        Rect panel = new Rect((screenWidth - panelWidth) / 2, HubTabLayout.panelTop(screenHeight, panelHeight),
                panelWidth, panelHeight);
        int sidebar = panelWidth >= 760 && panelHeight >= 258 ? 174 : 42;
        Rect sections = new Rect(panel.x() + 8, panel.y() + 62, sidebar - 16,
                Math.max(0, panel.height() - 78));
        int mainX = panel.x() + sidebar + 16;
        int mainWidth = Math.max(1, panel.right() - 18 - mainX);
        Rect subpages = hasSubpages
                ? new Rect(mainX, panel.y() + 70, mainWidth, 24)
                : new Rect(mainX, panel.y() + 70, 0, 0);
        int contentY = Math.min(panel.bottom() - 16, hasSubpages ? panel.y() + 106 : panel.y() + 74);
        Rect content = new Rect(mainX, contentY, mainWidth,
                Math.max(0, panel.bottom() - 16 - contentY));
        return new Layout(panel, sections, subpages, content);
    }

    enum Group {
        DOMESTIC(Section.TERRITORY), FOREIGN(Section.DIPLOMACY), OTHER(Section.REGION);

        final Section first;
        Group(Section first) { this.first = first; }
    }

    /** Technology opens a separate screen, inserted just before foreign affairs. */
    record Sidebar(Rect area, boolean technology) {
        private static final int SECTION_COUNT = Section.values().length;
        private static final Group[] GROUPS = Group.values();

        private int count() { return SECTION_COUNT + (technology ? 1 : 0); }

        private int space() {
            if (area.width() > 40 && area.height() >= count()*21 + GROUPS.length*18) return 18;
            return Math.clamp((area.height()-count()*10)/GROUPS.length, 0, 7);
        }

        private Rect row(int index) {
            int gap = space();
            int step = Math.min(38, (area.height()-GROUPS.length*gap)/count());
            int top = area.y() + index*step;
            for (Group group : GROUPS) if (index >= indexOf(group.first)) top += gap;
            return new Rect(area.x(), top, area.width(), Math.max(1,step-(step>=14?3:1)));
        }

        private int indexOf(Section section) {
            return section.ordinal() + (technology && section.ordinal() >= Section.DIPLOMACY.ordinal() ? 1 : 0);
        }

        Rect section(Section section) { return row(indexOf(section)); }
        Rect technologyButton() { return row(Section.DIPLOMACY.ordinal()); }

        Rect heading(Group group) {
            Rect first = section(group.first);
            return new Rect(area.x(), first.y()-space(), area.width(), space());
        }
    }

    static Rect item(Rect row, int index, int count) {
        int safeCount = Math.max(1, count);
        int left = row.x() + row.width() * index / safeCount;
        int right = row.x() + row.width() * (index + 1) / safeCount;
        return new Rect(left, row.y(), Math.max(1, right - left), row.height());
    }

    record Layout(Rect panel, Rect sections, Rect subpages, Rect content) { }
}
