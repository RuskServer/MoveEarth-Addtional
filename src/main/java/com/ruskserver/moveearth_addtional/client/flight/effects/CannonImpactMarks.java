package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;
import java.util.Objects;

import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.SMOKE_RENDER;

final class CannonImpactMarks {
    private static final int MAX_MARKS = 160;
    private static final int MARK_MILLIS = 25_000;
    private static final int MARK_FADE_MILLIS = 4_000;
    private static final int MARK_KIND = 6;
    private static final double FACE_OFFSET = .003;

    private static final ArrayDeque<Mark> MARKS = new ArrayDeque<>();

    private record Mark(CannonEffectPackets.ImpactFace face, BlockState state, double radius, int seed, long time) {}

    private CannonImpactMarks() {}

    static boolean active() { return !MARKS.isEmpty(); }

    static void clear() { MARKS.clear(); }

    static void expire(ClientLevel level, long time) {
        MARKS.removeIf(mark -> time - mark.time >= MARK_MILLIS || terrainChanged(level, mark));
    }

    static void add(CannonEffectPackets.ImpactFace face, BlockState state, double radius, int seed, long time) {
        for (var iterator = MARKS.iterator(); iterator.hasNext();) {
            var mark = iterator.next();
            var prior = mark.face;
            if (prior.generation() != face.generation() || !prior.cell().equals(face.cell())
                    || prior.face() != face.face() || !Objects.equals(prior.anchor(), face.anchor())
                    || prior.point().distanceToSqr(face.point()) >= .11 * .11) continue;
            if (mark.radius >= radius) return;
            iterator.remove();
        }
        if (MARKS.size() >= MAX_MARKS) MARKS.removeFirst();
        MARKS.addLast(new Mark(face, state, radius, seed, time));
    }

    private static boolean terrainChanged(ClientLevel level, Mark mark) {
        var face = mark.face;
        return face.anchor() == null && level.hasChunkAt(face.cell()) && level.getBlockState(face.cell()) != mark.state;
    }

    static void render(ClientLevel level, RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, Vec3 camera, long time) {
        VertexConsumer out = null;
        for (var iterator = MARKS.iterator(); iterator.hasNext();) {
            var mark = iterator.next();
            if (time - mark.time < 65) continue;
            var face = mark.face;
            ShipTransform pose = null;
            LunarClient.RenderedHull hull = null;
            if (face.anchor() != null) {
                hull = VehicleRenderFrame.attachedHull(face.anchor(), face.generation(), event.getRenderTick());
                if (hull == null) continue;
                if (hull.blocks().get(face.cell()) != mark.state) {
                    iterator.remove();
                    continue;
                }
                pose = hull.transform();
            } else if (!level.hasChunkAt(face.cell())) continue;
            var position = pose == null ? face.point() : pose.toWorld(face.point());
            if (camera.distanceToSqr(position) > 80 * 80
                    || !event.getFrustum().isVisible(new AABB(position, position).inflate(1))) continue;
            if (out == null) out = buffers.getBuffer(SMOKE_RENDER);
            int fade = (int) (255 * Math.clamp((time - mark.time - MARK_MILLIS + MARK_FADE_MILLIS)
                    / (double) MARK_FADE_MILLIS, 0, 1));
            var normal = Vec3.atLowerCornerOf(face.face().getNormal());
            var worldNormal = pose == null ? normal : VehicleRenderFrame.direction(pose, normal);
            int lighting = level.getMaxLocalRawBrightness(BlockPos.containing(position.add(worldNormal.scale(.025))));
            int light = 53 + 202 * lighting / 15;
            paintMark(out, level, mark, hull, pose, camera, normal, fade, light);
        }
        if (out != null) buffers.endBatch(SMOKE_RENDER);
    }

    private static void paintMark(VertexConsumer out, ClientLevel level, Mark mark, LunarClient.RenderedHull hull, ShipTransform pose,
                                  Vec3 camera, Vec3 normal, int fade, int light) {
        var face = mark.face;
        var axis = face.face().getAxis();
        var u = axis == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        var v = axis == Direction.Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
        var origin = face.point().add(normal.scale(FACE_OFFSET));
        var fromCell = face.point().subtract(Vec3.atLowerCornerOf(face.cell()));
        double x = fromCell.dot(u), y = fromCell.dot(v);
        double r = mark.radius;
        // Continue the circle across matching coplanar blocks. Clip it at any exposed edge.
        int minX = (int) Math.floor(x - r), maxX = (int) Math.floor(x + r);
        int minY = (int) Math.floor(y - r), maxY = (int) Math.floor(y + r);
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dy = minY; dy <= maxY; dy++) {
                if (dx != 0 || dy != 0) {
                    var next = face.cell().offset((int) (u.x * dx + v.x * dy),
                            (int) (u.y * dx + v.y * dy), (int) (u.z * dx + v.z * dy));
                    if (hull == null && !level.hasChunkAt(next)) continue;
                    var state = hull == null ? level.getBlockState(next) : hull.blocks().get(next);
                    if (state != mark.state) continue;
                }
                double x0 = Math.max(-r, dx - x), x1 = Math.min(r, dx + 1 - x);
                double y0 = Math.max(-r, dy - y), y1 = Math.min(r, dy + 1 - y);
                if (x1 <= x0 || y1 <= y0) continue;
                markVertex(out, origin, u, v, pose, camera, x0, y0, r, fade, mark.seed, light);
                markVertex(out, origin, u, v, pose, camera, x1, y0, r, fade, mark.seed, light);
                markVertex(out, origin, u, v, pose, camera, x1, y1, r, fade, mark.seed, light);
                markVertex(out, origin, u, v, pose, camera, x0, y1, r, fade, mark.seed, light);
            }
        }
    }

    private static void markVertex(VertexConsumer out, Vec3 origin, Vec3 u, Vec3 v, ShipTransform pose, Vec3 camera,
                                   double x, double y, double radius, int fade, int seed, int light) {
        var point = origin.add(u.scale(x)).add(v.scale(y));
        var relative = (pose == null ? point : pose.toWorld(point)).subtract(camera);
        out.addVertex((float) relative.x, (float) relative.y, (float) relative.z)
                .setUv((float) (.5 + x / (2 * radius)), (float) (.5 + y / (2 * radius)))
                .setColor(fade, MARK_KIND, seed, light).setUv2(0, 0);
    }
}
