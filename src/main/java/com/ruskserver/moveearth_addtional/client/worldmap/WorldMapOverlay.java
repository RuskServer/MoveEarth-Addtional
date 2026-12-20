package com.ruskserver.moveearth_addtional.client.worldmap;

import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapLayers.Layer;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.s2.territory.ClaimArea;
import com.ruskserver.moveearth_addtional.terrain.SkyCapitalIsland;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

final class WorldMapOverlay {
    private final WorldMapLayers layers;
    WorldMapOverlay(WorldMapLayers layers) { this.layers = layers; }

    private static final int OWN_TERRITORY = 0x68E09B;
    private static final int CAPITAL_BOUNDARY = 0xFFE4BAF5;
    private static final int NOTES_COLOR = 0xFFD9AD65;
    private List<Feature> features = List.of();
    private List<Note> notes = List.of();
    private final Map<Long, Feature> claims = new HashMap<>();
    private final Map<Long, ItemStack> plantResources = new HashMap<>();
    private final Map<Long, Long> capitalLand = new HashMap<>();
    private List<BlockPos> vaults = List.of();
    private static final int VAULT_COLOR = 0xFFFF838B;

    void replaceVaults(List<BlockPos> sites) { vaults = List.copyOf(sites); }

    private String home = "";

    void replace(String home, List<Feature> features, List<Note> notes) {
        this.home = home;
        this.features = List.copyOf(features);
        this.notes = List.copyOf(notes);
        claims.clear();
        for (var feature : features) {
            if (feature.kind() == Kind.CLAIM) {
                for (int x = feature.x(); x <= feature.endX(); x++) claims.put(ChunkPos.asLong(x, feature.z()), feature);
            }
        }
    }

    void replacePlantResources(List<PlantResource> resources) {
        plantResources.clear();
        for (var resource : resources) {
            var stack = BuiltInRegistries.ITEM.get(resource.item()).getDefaultInstance();
            if (!stack.isEmpty()) plantResources.put(resource.pos().asLong(), stack);
        }
    }

    void replaceCapitalLand(List<CapitalLand> islands) {
        capitalLand.clear();
        for (var island : islands) {
            SkyCapitalIsland.visitFootprint(new ChunkPos(island.center()), island.mask(),
                    chunk -> capitalLand.put(chunk.toLong(), island.center()));
        }
    }

    boolean own(ChunkPos chunk) {
        var owner = claims.get(chunk.toLong());
        return owner != null && !home.isEmpty() && home.equals(owner.label());
    }

    boolean containsForeign(ClaimArea area) {
        for (int z = area.minZ(); z <= area.maxZ(); z++) {
            for (int x = area.minX(); x <= area.maxX(); x++) {
                var feature = claims.get(ChunkPos.asLong(x, z));
                if (feature != null && !feature.label().equals(home)) return true;
            }
        }
        return false;
    }

    String owner(ChunkPos chunk) {
        var feature = claims.get(chunk.toLong());
        return feature == null ? "" : feature.label();
    }

    private int color(Feature feature) {
        return feature.label().equals(home) ? OWN_TERRITORY : feature.color() & 0xFFFFFF;
    }

    void renderLand(GuiGraphics graphics, WorldMapViewport view, int width, int height) {
        int minX = view.chunk(0, 0, width, height).x(), maxX = view.chunk(width, 0, width, height).x();
        if (layers.show(Layer.CLAIMS)) for (var row : features) {
            if (row.kind() != Kind.CLAIM || row.endX() < minX || row.x() > maxX) continue;
            int top = view.z(row.z() * 16.0, height), bottom = view.z((row.z() + 1) * 16.0, height);
            if (bottom <= 0 || top >= height || bottom <= top) continue;
            int left = view.x(row.x() * 16.0, width), right = view.x((row.endX() + 1) * 16.0, width);
            int color = color(row);
            graphics.fill(left, top, right, bottom, 0x48000000 | color);
            graphics.fill(left, top, left + 1, bottom, 0xE0000000 | color);
            graphics.fill(right - 1, top, right, bottom, 0xE0000000 | color);
            for (int x = Math.max(row.x(), minX); x <= Math.min(row.endX(), maxX); x++) {
                int sx = view.x(x * 16.0, width), ex = view.x((x + 1) * 16.0, width);
                if (ex <= sx) continue;
                if (!sameNation(row, x, row.z() - 1)) graphics.fill(sx, top, ex, top + 1, 0xE0000000 | color);
                if (!sameNation(row, x, row.z() + 1)) graphics.fill(sx, bottom - 1, ex, bottom, 0xE0000000 | color);
            }
        }
        if (layers.show(Layer.BOUNDARY)) renderCapitalBoundaries(graphics, view, width, height);
    }

    private void renderCapitalBoundaries(GuiGraphics graphics, WorldMapViewport view, int width, int height) {
        for (var entry : capitalLand.entrySet()) {
            int x = ChunkPos.getX(entry.getKey()), z = ChunkPos.getZ(entry.getKey());
            int left = view.x(x * 16.0, width), right = view.x((x + 1) * 16.0, width);
            int top = view.z(z * 16.0, height), bottom = view.z((z + 1) * 16.0, height);
            if (right <= 0 || bottom <= 0 || left >= width || top >= height || right <= left || bottom <= top) continue;
            long center = entry.getValue();
            int dx = x - ChunkPos.getX(center), dz = z - ChunkPos.getZ(center);
            if (dx >= -5 && dx <= 4 && dz >= -5 && dz <= 4) {
                if (dx == -5) graphics.fill(left,top,left+1,bottom,0xFFA0DCDA);
                if (dx == 4) graphics.fill(right-1,top,right,bottom,0xFFA0DCDA);
                if (dz == -5) graphics.fill(left,top,right,top+1,0xFFA0DCDA);
                if (dz == 4) graphics.fill(left,bottom-1,right,bottom,0xFFA0DCDA);
            }
            if (!sameIsland(center, x - 1, z)) graphics.fill(left, top, left + 1, bottom, CAPITAL_BOUNDARY);
            if (!sameIsland(center, x + 1, z)) graphics.fill(right - 1, top, right, bottom, CAPITAL_BOUNDARY);
            if (!sameIsland(center, x, z - 1)) graphics.fill(left, top, right, top + 1, CAPITAL_BOUNDARY);
            if (!sameIsland(center, x, z + 1)) graphics.fill(left, bottom - 1, right, bottom, CAPITAL_BOUNDARY);
        }
    }

    private boolean sameIsland(long center, int x, int z) {
        var neighbor = capitalLand.get(ChunkPos.asLong(x, z));
        return neighbor != null && neighbor == center;
    }

    private boolean sameNation(Feature row, int x, int z) {
        return row.label().equals(owner(new ChunkPos(x, z)));
    }

    static WorldMapUiArea area(WorldMapViewport view, ClaimArea area, int width, int height) {
        int x0 = view.x(area.minX() * 16.0, width), y0 = view.z(area.minZ() * 16.0, height);
        int x1 = view.x((area.maxX() + 1) * 16.0, width), y1 = view.z((area.maxZ() + 1) * 16.0, height);
        return new WorldMapUiArea(x0, y0, x1, y1);
    }

    record WorldMapUiArea(int left, int top, int right, int bottom) {
        void paint(GuiGraphics graphics, int fill, int border) {
            if (right <= left || bottom <= top) return;
            graphics.fill(left, top, right, bottom, fill);
            MoveEarthUi.drawBorder(graphics, new MoveEarthUi.Rect(left, top, right - left, bottom - top), border);
        }
    }

    static void renderDraft(GuiGraphics graphics, WorldMapViewport view, int width, int height, Set<Long> draft) {
        for (long encoded : draft) {
            int x = ChunkPos.getX(encoded), z = ChunkPos.getZ(encoded);
            area(view, ClaimArea.between(x, z, x, z), width, height).paint(graphics, 0x408AB3FF, 0xBC8AB3FF);
        }
    }

    void renderMarkers(GuiGraphics graphics, Font font, WorldMapViewport view, int width, int height) {
        for (var feature : features) {
            if (feature.kind() == Kind.CLAIM || !layers.feature(feature.kind())) continue;
            int x = view.x(feature.x() + 0.5, width), y = view.z(feature.z() + 0.5, height);
            if (!onscreen(x, y, width, height)) continue;
            var icon = switch (feature.kind()) {
                case CAPITAL -> MoveEarthIcon.HOME;
                case OUTPOST -> MoveEarthIcon.CLAIM;
                default -> MoveEarthIcon.REGION;
            };
            graphics.fill(x - 8, y - 8, x + 8, y + 8, MoveEarthUi.PANEL);
            var resource = plantResource(feature);
            if (resource != null) graphics.renderItem(resource, x - 8, y - 8);
            else icon.draw(graphics, x - 6, y - 6, 12, 0xFF000000 | color(feature));
            if (view.scale() >= 0.65 && feature.kind() != Kind.OUTPOST) {
                var label = feature.label();
                if (feature.kind() == Kind.PLANT && label.isBlank() && resource != null) {
                    label = resource.getHoverName().getString();
                }
                textTag(graphics, font, label, x, y + 11, 0xFF000000 | color(feature));
            }
        }
        if (layers.show(Layer.VAULTS)) for (var site : vaults) {
            int x = view.x(site.getX() + 0.5, width), y = view.z(site.getZ() + 0.5, height);
            if (!onscreen(x, y, width, height)) continue;
            graphics.fill(x - 8, y - 8, x + 8, y + 8, MoveEarthUi.PANEL);
            MoveEarthIcon.VAULT.draw(graphics, x - 6, y - 6, 12, VAULT_COLOR);
            if (view.scale() >= 0.65) textTag(graphics, font,
                    Component.translatable("block.moveearth_addtional.subspace_vault").getString(), x, y + 11, VAULT_COLOR);
        }
        if (layers.show(Layer.NOTES)) for (var note : notes) drawNote(graphics, font, view, width, height, note);
    }

    Component hover(WorldMapViewport view, int width, int height, int mouseX, int mouseY) {
        var note = noteAt(view, width, height, mouseX, mouseY);
        if (note != null) return Component.literal(note.label());
        if (layers.show(Layer.VAULTS)) for (var site : vaults) {
            if (Math.abs(view.x(site.getX() + 0.5, width) - mouseX) <= 8
                    && Math.abs(view.z(site.getZ() + 0.5, height) - mouseY) <= 8)
                return WorldMapScreen.label("vault", site.getX(), site.getZ());
        }
        for (var feature : features) {
            if (feature.kind() != Kind.CLAIM && layers.feature(feature.kind()) && Math.abs(view.x(feature.x() + 0.5, width) - mouseX) <= 8
                    && Math.abs(view.z(feature.z() + 0.5, height) - mouseY) <= 8) return featureLabel(feature);
        }
        var cell = view.chunk(mouseX, mouseY, width, height);
        var owner = layers.show(Layer.CLAIMS) ? owner(new ChunkPos(cell.x(), cell.z())) : "";
        if (layers.show(Layer.BOUNDARY) && capitalLand.containsKey(ChunkPos.asLong(cell.x(), cell.z()))) {
            return owner.isEmpty() ? WorldMapScreen.label("capital_land")
                    : WorldMapScreen.label("capital_land_owner", owner);
        }
        return owner.isEmpty() ? null : Component.literal(owner);
    }

    Note noteAt(WorldMapViewport view, int width, int height, double x, double y) {
        if (!layers.show(Layer.NOTES)) return null;
        for (var note : notes.reversed()) {
            if (note.points().isEmpty()) continue;
            var p = note.points().getFirst();
            if (Math.abs(view.x(p.getX() + 0.5, width) - x) <= 8
                    && Math.abs(view.z(p.getZ() + 0.5, height) - y) <= 8) return note;
        }
        return null;
    }

    private ItemStack plantResource(Feature feature) {
        return feature.kind() == Kind.PLANT ? plantResources.get(BlockPos.asLong(feature.x(), feature.y(), feature.z())) : null;
    }

    private Component featureLabel(Feature feature) {
        var resource = plantResource(feature);
        if (resource != null) {
            return WorldMapScreen.label("plant_resource", feature.label(), resource.getHoverName());
        }
        return WorldMapScreen.label(feature.kind().name().toLowerCase(java.util.Locale.ROOT), feature.label());
    }

    private static void drawNote(GuiGraphics graphics, Font font, WorldMapViewport view, int width, int height, Note note) {
        var points = note.points();
        if (points.isEmpty()) return;
        for (int i = 1; i < points.size(); i++) line(graphics, view, width, height, points.get(i - 1), points.get(i));
        if (note.shape() == Shape.AREA && points.size() >= 3) line(graphics, view, width, height, points.getLast(), points.getFirst());
        var anchor = points.getFirst();
        int x = view.x(anchor.getX() + 0.5, width), z = view.z(anchor.getZ() + 0.5, height);
        if (!onscreen(x, z, width, height)) return;
        graphics.fill(x - 5, z - 5, x + 6, z + 6, MoveEarthUi.PANEL);
        MoveEarthIcon.PAINT.draw(graphics, x - 4, z - 4, 9, NOTES_COLOR);
        if (note.shape() == Shape.TEXT) textTag(graphics, font, note.label(), x, z + 8, NOTES_COLOR);
    }

    private static void line(GuiGraphics graphics, WorldMapViewport view, int width, int height, BlockPos a, BlockPos b) {
        int x = view.x(a.getX() + 0.5, width), y = view.z(a.getZ() + 0.5, height);
        int endX = view.x(b.getX() + 0.5, width), endY = view.z(b.getZ() + 0.5, height);
        if (Math.max(x, endX) < 0 || Math.min(x, endX) >= width || Math.max(y, endY) < 0 || Math.min(y, endY) >= height) return;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2((double) endY - y, (double) endX - x)));
        graphics.fill(0, -1, (int) Math.hypot((double) endX - x, (double) endY - y), 1, NOTES_COLOR);
        graphics.pose().popPose();
    }

    private static boolean onscreen(int x, int y, int width, int height) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    private static void textTag(GuiGraphics graphics, Font font, String label, int x, int y, int color) {
        label = font.plainSubstrByWidth(label, 148);
        int left = x - font.width(label) / 2, right = left + font.width(label);
        graphics.fill(left - 3, y - 1, right + 3, y + 10, MoveEarthUi.PANEL);
        graphics.drawString(font, label, left, y, color, false);
    }
}
