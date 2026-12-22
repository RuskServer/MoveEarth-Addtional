package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.Marker;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.MarkerKind;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class WorldMapPlayerTray {
    private static final int ROW_HEIGHT = 20;
    private static final int HEADER = 29;
    private static final int GRIP_WIDTH = 11;
    private static final int GRIP_HEIGHT = 32;
    private static final int SLIDE_MS = 170;
    private static final int MAX_ROWS = 9;

    private List<Marker> players = List.of();
    private final List<Row> rows = new ArrayList<>();
    private Rect grip;
    private Rect panel;
    private Rect viewport;
    private int offset;
    private long lastFrame;
    private double slide;

    private record Row(Rect bounds, java.util.UUID player) {}

    void replace(List<Marker> markers, WorldMapLayers layers) {
        players = markers.stream().filter(marker -> layers.show(marker.kind()==MarkerKind.PLAYER ? WorldMapLayers.Layer.PLAYERS : WorldMapLayers.Layer.VEHICLES))
                .sorted(Comparator.comparing(Marker::kind).thenComparing(Marker::label, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    void close() {
        grip = null;
        panel = null;
        viewport = null;
        rows.clear();
        lastFrame = 0;
        slide = 0;
    }

    void draw(GuiGraphics graphics, Font font, int width, int height, int top, int mouseX, int mouseY) {
        int panelWidth = Math.min(184, width - GRIP_WIDTH);
        int visibleRows = Math.clamp((height - top - HEADER - 32) / ROW_HEIGHT, 1, MAX_ROWS);
        int visibleHeight = Math.min(visibleRows, Math.max(1, players.size())) * ROW_HEIGHT;
        var restingGrip = new Rect(width - GRIP_WIDTH, top, GRIP_WIDTH, GRIP_HEIGHT);
        boolean open = (grip == null ? restingGrip.contains(mouseX, mouseY) : contains(mouseX, mouseY));
        long now = Util.getMillis();
        double step = lastFrame == 0 ? 0 : Math.clamp((now - lastFrame) / (double) SLIDE_MS, 0, 1);
        lastFrame = now;
        slide = Math.clamp(slide + (open ? step : -step), 0, 1);
        double eased = slide * slide * (3 - 2 * slide);
        int left = width - (int) Math.round(panelWidth * eased);
        rows.clear();
        grip = new Rect(left - GRIP_WIDTH, top, GRIP_WIDTH, GRIP_HEIGHT);
        drawPanel(graphics, grip);
        int gripX = grip.x() + 3;
        int middle = top + GRIP_HEIGHT / 2;
        for (int y = middle - 4; y <= middle + 4; y += 4) {
            graphics.fill(gripX, y, gripX + 5, y + 1, open ? ACCENT : MUTED);
        }
        if (left == width) {
            panel = null;
            viewport = null;
            return;
        }

        panel = new Rect(left, top, panelWidth, HEADER + visibleHeight + 6);
        viewport = new Rect(panel.x() + 6, top + HEADER, panelWidth - 17, visibleHeight);
        drawPanel(graphics, panel);
        MoveEarthIcon.PEOPLE.draw(graphics, panel.x() + 8, top + 8, 13, ACCENT);
        graphics.drawString(font, WorldMapScreen.label("visible_players"), panel.x() + 27, top + 10, TEXT, false);
        graphics.fill(panel.x() + 6, top + 25, panel.right() - 6, top + 26, BORDER);

        if (players.isEmpty()) {
            graphics.drawString(font, WorldMapScreen.label("no_visible_players"),
                    viewport.x() + 4, viewport.y() + 6, MUTED, false);
            return;
        }
        int contentHeight = players.size() * ROW_HEIGHT;
        offset = Math.clamp(offset, 0, Math.max(0, contentHeight - viewport.height()));
        graphics.enableScissor(viewport.x(), viewport.y(), viewport.right(), viewport.bottom());
        int first = offset / ROW_HEIGHT;
        for (int i = first; i < players.size(); i++) {
            int y = viewport.y() + i * ROW_HEIGHT - offset;
            if (y >= viewport.bottom()) break;
            var player = players.get(i);
            var bounds = new Rect(viewport.x(), y, viewport.width(), ROW_HEIGHT - 2);
            boolean ship = player.kind() == MarkerKind.VEHICLE;
            String name = font.plainSubstrByWidth(WorldMapMarkersView.name(player), bounds.width() - 47);
            boolean hovered = viewport.contains(mouseX, mouseY) && bounds.contains(mouseX, mouseY);
            drawCard(graphics, bounds, ACCENT, false, hovered);
            (ship ? MoveEarthIcon.AIRSHIP : MoveEarthIcon.PEOPLE).draw(graphics, bounds.x()+4, y+3, 12, ship ? ACCENT : MUTED);
            graphics.drawString(font, name, bounds.x() + 21, y + 5, ship ? ACCENT : TEXT, false);
            MoveEarthIcon.LOCATE.draw(graphics, bounds.right() - 17, y + 3, 12, hovered ? ACCENT : MUTED);
            rows.add(new Row(bounds, player.id()));
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(viewport.right() + 3, viewport.y(), 4, viewport.height()),
                viewport.height(), contentHeight, offset);
    }

    boolean contains(double x, double y) {
        return panel != null && panel.contains(x, y) || grip != null && grip.contains(x, y);
    }

    boolean scrollAt(double x, double y, double wheel) {
        if (!contains(x, y)) return false;
        if (viewport != null) offset = scroll(offset, wheel, ROW_HEIGHT, players.size() * ROW_HEIGHT, viewport.height());
        return true;
    }

    Marker target(double x, double y) {
        if (viewport == null || !viewport.contains(x, y)) return null;
        for (var row : rows) {
            if (row.bounds().contains(x, y)) {
                // The map refreshes while open. Resolve the clicked ID against the newest visible positions.
                return players.stream().filter(player -> player.id().equals(row.player())).findFirst().orElse(null);
            }
        }
        return null;
    }
}
