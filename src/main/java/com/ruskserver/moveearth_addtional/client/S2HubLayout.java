package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;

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
        int sidebar = panelWidth >= 760 ? 174 : 42;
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

    static Rect navigationItem(Layout layout, int index, int count) {
        Rect area = layout.sections();
        int step = Math.min(38, area.height() / Math.max(1, count));
        return new Rect(area.x(), area.y() + index * step, area.width(), Math.max(1, step - 3));
    }

    static Rect item(Rect row, int index, int count) {
        int safeCount = Math.max(1, count);
        int left = row.x() + row.width() * index / safeCount;
        int right = row.x() + row.width() * (index + 1) / safeCount;
        return new Rect(left, row.y(), Math.max(1, right - left), row.height());
    }

    record Layout(Rect panel, Rect sections, Rect subpages, Rect content) { }
}
