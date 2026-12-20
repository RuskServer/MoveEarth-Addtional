package com.ruskserver.moveearth_addtional.s2.combat;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.block.BlockRayTrace;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class BulletMagnetism {
    public interface Flags { boolean moveearth$explosive(); }
    private static final double RANGE = 48;
    private static final double COS_LIMIT = Math.cos(Math.toRadians(1));

    public static Vec3 adjust(EntityKineticBullet bullet, float pitch, float yaw) {
        var from = RealPlayers.real(bullet.getOwner());
        if (from == null || !AimPreference.active(from) || !SuppressionService.eligible(from)
                || !(bullet instanceof Flags flags) || flags.moveearth$explosive()
                || !Float.isFinite(pitch) || !Float.isFinite(yaw)) return null;
        Vec3 start = bullet.position();
        Vec3 look = Vec3.directionFromRotation(pitch, yaw).normalize();
        Vec3 end = start.add(look.scale(RANGE));
        ServerPlayer candidate = null;
        for (var other : from.serverLevel().players()) {
            if (other == from || other.isSpectator() || !other.isAlive()
                    || other.distanceToSqr(start) > RANGE * RANGE) continue;
            var box = other.getBoundingBox();
            if (box.inflate(.18).clip(start, end).isEmpty()) continue;
            // A direct hit, a friendly in the way or two overlapping choices always preserve manual aim.
            if (candidate != null || box.clip(start, end).isPresent() || box.inflate(.18).contains(start)
                    || RealPlayers.real(other) == null || !SuppressionService.eligible(other)
                    || !SuppressionService.opposed(from, other, bullet)) return null;
            candidate = other;
        }
        if (candidate == null) return null;
        Vec3 point = correction(start, look, candidate.getBoundingBox());
        if (point == null || !clear(bullet, start, point)
                || !clear(bullet, start, start.add(look.scale(point.distanceTo(start))))) return null;
        return point.subtract(start).normalize();
    }

    static Vec3 correction(Vec3 start, Vec3 look, AABB box) {
        double depth = box.getCenter().subtract(start).dot(look);
        if (!(depth > 0 && depth <= RANGE) || box.clip(start, start.add(look.scale(RANGE))).isPresent()) return null;
        Vec3 along = start.add(look.scale(depth));
        var inner = box.deflate(.045);
        Vec3 point = new Vec3(Math.clamp(along.x, inner.minX, inner.maxX),
                Math.clamp(along.y, inner.minY, inner.maxY), Math.clamp(along.z, inner.minZ, inner.maxZ));
        if (point.distanceToSqr(along) > .18 * .18
                || point.subtract(start).normalize().dot(look) < COS_LIMIT) return null;
        return point;
    }

    private static boolean clear(EntityKineticBullet bullet, Vec3 start, Vec3 end) {
        var clip = new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bullet);
        return bullet.level().clip(clip).getType() == HitResult.Type.MISS
                && BlockRayTrace.rayTraceBlocks(bullet.level(), clip).getType() == HitResult.Type.MISS;
    }
}
