package com.ruskserver.moveearth_addtional.client.worldmap;

import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.Marker;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.MarkerKind;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

final class WorldMapMarkersView {
    private static final int DARK = 0xFF131923;
    private static final int HOVER_LIMIT = 12;

    private WorldMapMarkersView() {}

    static List<Component> draw(GuiGraphics graphics, Font font, WorldMapViewport view, int width, int height,
                                WorldMapLayers layers, List<Marker> markers, Vec3 self, float selfYaw, int mouseX, int mouseY) {
        var hover = new ArrayList<Component>();
        var labelBounds = new ArrayList<MoveEarthUi.Rect>();
        for (var marker : markers) {
            if (!layers.show(marker.kind() == MarkerKind.VEHICLE
                    ? WorldMapLayers.Layer.VEHICLES : WorldMapLayers.Layer.PLAYERS)) continue;
            int x = view.x(marker.x(), width);
            int y = view.z(marker.z(), height);
            if (x < -6 || x > width + 6 || y < -6 || y > height + 6) continue;
            if (marker.kind() == MarkerKind.VEHICLE) {
                diamond(graphics, x, y, 5, DARK);
                diamond(graphics, x, y, 3, MoveEarthUi.GOLD);
                if (!marker.label().isBlank() && view.scale() >= 1) {
                    var text = font.plainSubstrByWidth(marker.label(), 96);
                    var area = new MoveEarthUi.Rect(x + 7, y - 6, font.width(text) + 6, 12);
                    if (labelBounds.stream().noneMatch(other -> overlaps(other, area))) {
                        labelBounds.add(area);
                        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), 0xDA131923);
                        graphics.drawString(font, text, area.x() + 3, area.y() + 2, MoveEarthUi.GOLD, false);
                    }
                }
            } else {
                graphics.fill(x - 3, y - 3, x + 4, y + 4, DARK);
                graphics.fill(x - 2, y - 2, x + 3, y + 3, MoveEarthUi.TEXT);
            }
            if (near(x, y, mouseX, mouseY)) {
                hover.add(marker.label().isBlank() ? WorldMapScreen.label("own_vehicle")
                        : Component.literal(marker.label()));
            }
        }
        if (self != null) {
            int x = view.x(self.x, width);
            int y = view.z(self.z, height);
            selfArrow(graphics, x, y, selfYaw);
            if (near(x, y, mouseX, mouseY)) hover.addFirst(WorldMapScreen.label("you"));
        }
        if (hover.size() <= HOVER_LIMIT) return hover;
        var visible = new ArrayList<>(hover.subList(0, HOVER_LIMIT));
        visible.add(WorldMapScreen.label("more_markers", hover.size() - HOVER_LIMIT));
        return visible;
    }

    private static boolean near(int x, int y, int mouseX, int mouseY) {
        return Math.abs(x - mouseX) <= 6 && Math.abs(y - mouseY) <= 6;
    }

    private static boolean overlaps(MoveEarthUi.Rect first, MoveEarthUi.Rect second) {
        return first.x() < second.right() && second.x() < first.right()
                && first.y() < second.bottom() && second.y() < first.bottom();
    }

    private static void selfArrow(GuiGraphics graphics, int x, int y, float yaw) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + 0.5F, y + 0.5F, 0);
        // The map is north-up, while Minecraft yaw zero points south.
        pose.mulPose(Axis.ZP.rotationDegrees(yaw + 180));
        for (int row = -9; row <= 4; row++) {
            int span = (row + 10) / 2;
            graphics.fill(-span, row, span + 1, row + 1, DARK);
        }
        for (int row = -7; row <= 2; row++) {
            int span = (row + 7) / 2;
            graphics.fill(-span, row, span + 1, row + 1, MoveEarthUi.ACCENT);
        }
        graphics.fill(-4, 3, -2, 4, MoveEarthUi.ACCENT);
        graphics.fill(3, 3, 5, 4, MoveEarthUi.ACCENT);
        pose.popPose();
    }

    private static void diamond(GuiGraphics graphics, int x, int y, int radius, int color) {
        for (int row = -radius; row <= radius; row++) {
            int span = radius - Math.abs(row);
            graphics.fill(x - span, y + row, x + span + 1, y + row + 1, color);
        }
    }
}
