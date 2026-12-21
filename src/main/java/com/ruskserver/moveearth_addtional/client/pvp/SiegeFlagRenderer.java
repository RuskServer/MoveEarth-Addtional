package com.ruskserver.moveearth_addtional.client.pvp;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.siege.IslandWarPackets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.*;

import static com.ruskserver.moveearth_addtional.client.pvp.PvpHardpointRenderer.*;
import static com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle.FLAG_HEIGHT_TOLERANCE;
import static com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle.FLAG_RADIUS;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class SiegeFlagRenderer {
    private record Battle(IslandWarPackets.Flags data, long expires) {}
    private record Floor(long expires, List<AABB> fill, List<AABB> rim) {}
    private static final Map<UUID, Battle> battles = new HashMap<>();
    private static final Map<BlockPos, Floor> floors = new HashMap<>();

    private SiegeFlagRenderer() {}

    public static void receive(IslandWarPackets.Flags data) {
        if (data.points().isEmpty()) battles.remove(data.war());
        else battles.put(data.war(), new Battle(data, Util.getMillis() + 5000));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        com.ruskserver.moveearth_addtional.client.flight.SiegeHud.reset();
        battles.clear();
        floors.clear();
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || battles.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.player == null) return;
        long now = Util.getMillis();
        battles.values().removeIf(b -> now >= b.expires || !level.dimension().location().equals(b.data.dimension()));
        floors.values().removeIf(f -> now >= f.expires);
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        boolean drawn = false;
        for (var battle : battles.values()) {
            for (var flag : battle.data.points()) {
                var pos = flag.pos();
                double x = pos.getX() + .5, z = pos.getZ() + .5;
                double dx = camera.x - x, dz = camera.z - z;
                if (dx*dx + dz*dz > 512*512) continue;
                int color = flag.contested() ? 0xFFBE42 : flag.attacker() == battle.data.attacking() ? 0x44CAFF : 0xFF525A;
                float r = (color >> 16) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f;
                // Real world coordinates and the normal depth test. Never stop at a roof or pull toward the camera.
                double top = Math.max(level.getMaxBuildHeight() + 256, camera.y + 512);
                var beam = new AABB(x - .095, pos.getY(), z - .095, x + .095, top, z + .095);
                if (event.getFrustum().isVisible(beam)) {
                    renderBox(pose, buffers, camera, beam, r, g, b, .92f);
                    renderBox(pose, buffers, camera, beam.inflate(.08, 0, .08), r, g, b, .16f);
                    drawn = true;
                }
                if (!pos.closerToCenterThan(camera, 96) || !event.getFrustum().isVisible(
                        new AABB(pos).inflate(FLAG_RADIUS, FLAG_HEIGHT_TOLERANCE, FLAG_RADIUS))) continue;
                var floor = floors.computeIfAbsent(pos, p -> sample(level, p, now));
                double scan = z + FLAG_RADIUS * (2.0 * (now % 1800) / 1800 - 1);
                for (var box : floor.fill) {
                    renderBox(pose, buffers, camera, box, r, g, b, flag.contested() ? .105f : .075f);
                    if (box.minZ <= scan && scan < box.maxZ) {
                        renderBox(pose, buffers, camera, new AABB(box.minX, box.maxY, scan - .035,
                                box.maxX, box.maxY + .02, scan + .035), r, g, b, .31f);
                    }
                }
                for (var box : floor.rim) renderBox(pose, buffers, camera, box, r, g, b, flag.contested() ? .82f : .66f);
                drawn = true;
            }
        }
        if (drawn) buffers.endBatch(RenderType.debugFilledBox());
    }

    // Sample the nearest walkable floor to the flag, not the top of a building above it.
    private static Floor sample(ClientLevel level, BlockPos pos, long now) {
        var fill = new ArrayList<AABB>();
        var rim = new ArrayList<AABB>();
        int radius = FLAG_RADIUS;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx*dx + dz*dz > (radius + 1)*(radius + 1)) continue;
                var cell = pos.offset(dx, 0, dz);
                if (!level.hasChunkAt(cell)) continue;
                double y = surface(level, cell) + FLOOR_OFFSET;
                if (!Double.isFinite(y)) continue;
                double x = cell.getX(), z = cell.getZ();
                if (Math.hypot(Math.abs(dx) + .5, Math.abs(dz) + .5) < radius - RAIL_WIDTH) {
                    fill.add(new AABB(x, y, z, x + 1, y + .018, z + 1));
                    continue;
                }
                // Subdivide only the perimeter cells, clipping both chords to the local block.
                for (int i = 0; i < 8; i++) {
                    double offset = dz - .5 + (i + .5) / 8;
                    if (Math.abs(offset) >= radius) continue;
                    double outer = Math.sqrt(radius*radius - offset*offset);
                    double inner = Math.sqrt(Math.max(0, Math.pow(radius - RAIL_WIDTH, 2) - offset*offset));
                    double center = pos.getX() + .5;
                    double row = z + i / 8.0;
                    strip(fill, x, y, row, center - inner, center + inner, .018);
                    strip(rim, x, y, row, center - outer, center - inner, RAIL_HEIGHT);
                    strip(rim, x, y, row, center + inner, center + outer, RAIL_HEIGHT);
                }
            }
        }
        return new Floor(now + 500, fill, rim);
    }

    private static void strip(List<AABB> out, double x, double y, double z, double left, double right, double height) {
        double lo = Math.max(x, left), hi = Math.min(x + 1, right);
        if (hi > lo) out.add(new AABB(lo, y, z, hi, y + height, z + .125));
    }

    private static double surface(ClientLevel level, BlockPos pos) {
        for (int i = 0; i <= FLAG_HEIGHT_TOLERANCE * 2; i++) {
            int delta = (i % 2 == 0) ? -i / 2 : (i + 1) / 2;
            var below = pos.above(delta - 1);
            var shape = level.getBlockState(below).getCollisionShape(level, below);
            if (shape.isEmpty()) continue;
            double y = below.getY() + shape.max(Direction.Axis.Y);
            if (Math.abs(y - pos.getY()) <= FLAG_HEIGHT_TOLERANCE
                    && level.getBlockState(below.above()).getCollisionShape(level, below.above()).isEmpty()) return y;
        }
        return Double.NaN;
    }
}
