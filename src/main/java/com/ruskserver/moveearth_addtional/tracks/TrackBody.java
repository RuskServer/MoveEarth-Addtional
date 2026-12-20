package com.ruskserver.moveearth_addtional.tracks;

import com.ruskserver.lunar.api.LunarShips;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** The parts of a moving body the track solver needs, in world coordinates. */
final class TrackBody {
    record Hit(Vec3 point, Vec3 normal, Object body) { }

    private final ServerLevel level;
    private final UUID key;
    private final LunarShips.RigidState lunar;

    private TrackBody(ServerLevel level, UUID key, LunarShips.RigidState lunar) {
        this.level = level;
        this.key = key;
        this.lunar = lunar;
    }

    static UUID at(ServerLevel level, BlockPos pos) {
        return LunarShips.shipAtBacking(level, pos).orElse(null);
    }

    static TrackBody resolve(ServerLevel level, Object key) {
        if (!(key instanceof UUID id)) return null;
        return LunarShips.rigidState(level, id).map(state -> new TrackBody(level, id, state)).orElse(null);
    }

    Object key() { return key; }
    double mass() { return lunar.mass(); }

    Vec3 worldPoint(Vec3 backing) {
        return lunar.transform().toWorld(backing.subtract(Vec3.atLowerCornerOf(lunar.backingOrigin())));
    }

    Vec3 worldDirection(Vec3 direction) {
        return lunar.transform().toWorld(direction).subtract(lunar.transform().origin());
    }

    Vec3 center() { return lunar.centerOfMass(); }
    Vec3 linear() { return lunar.velocity(); }
    Vec3 angular() { return lunar.angularVelocity(); }
    Vec3 gravity() { return new Vec3(0, -9.8, 0); }

    Set<Object> connected() {
        return new HashSet<>(LunarShips.connectedShips(level, key));
    }

    Vec3 velocityAt(Vec3 point) {
        return angular().cross(point.subtract(center())).add(linear());
    }

    void apply(Vec3 point, Vec3 impulse) {
        if (Double.isFinite(impulse.lengthSqr()))
            LunarShips.applyImpulse(level, key, lunar.transform().toLocal(point), impulse);
    }

    static Hit ray(ServerLevel level, Vec3 start, Vec3 end, Set<Object> ignored) {
        if (!level.hasChunkAt(BlockPos.containing(start)) || !level.hasChunkAt(BlockPos.containing(end))) return null;
        var context = new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty());
        var terrain = level.clip(context);
        Hit best = terrain.getType() == HitResult.Type.MISS ? null
                : new Hit(terrain.getLocation(), Vec3.atLowerCornerOf(terrain.getDirection().getNormal()), null);
        Set<UUID> ignoredLunar = new HashSet<>();
        for (Object key : ignored) if (key instanceof UUID id) ignoredLunar.add(id);
        var hit = LunarShips.clipHulls(level, start, end, ignoredLunar).orElse(null);
        if (hit != null && (best == null || start.distanceToSqr(hit.point()) < start.distanceToSqr(best.point()))) {
            return new Hit(hit.point(), hit.normal(), hit.ship());
        }
        return best;
    }
}
