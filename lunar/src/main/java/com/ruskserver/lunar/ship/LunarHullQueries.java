package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.physics.LunarPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Queries visible hull geometry while keeping ship lifecycle and storage in the service. */
final class LunarHullQueries {
    private LunarHullQueries() {}

    static Optional<AABB> findOverlappingHull(ServerLevel level, AABB region) {
        Objects.requireNonNull(region);
        ShipServer.commit(level);
        for (var ship : LunarShipData.get(level).ships()) {
            var bounds = ship.worldBounds();
            if (bounds.intersects(region)) return Optional.of(bounds);
        }
        return Optional.empty();
    }

    static Optional<LunarShips.HullHit> clipHulls(
        ServerLevel level, Vec3 start, Vec3 end, Set<UUID> ignored) {
        LunarShips.HullHit best = null;
        double distance = start.distanceToSqr(end);
        var bounds = new AABB(start, end).inflate(.001);
        var context = new ClipContext(start, end,
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
            CollisionContext.empty());
        for (var ship : ShipServer.ships(level)) {
            if (ship.save == null || ignored.contains(ship.circuit.identity())
                || !ship.pose.worldBounds(ship.layout.bounds()).inflate(.001).intersects(bounds)) continue;
            var hit = ship.layout.clipLocal(context, ship.pose.toLocal(start), ship.pose.toLocal(end));
            if (hit == null) continue;
            var local = hit.getLocation();
            var point = ship.pose.toWorld(local.x, local.y, local.z);
            double candidate = start.distanceToSqr(point);
            if (candidate >= distance) continue;
            var normal = hit.getDirection().getNormal();
            var rotated = ship.pose.rotation().rotate(new LunarPhysics.Vec(normal.getX(), normal.getY(), normal.getZ()));
            distance = candidate;
            var surface = new LunarShips.HitSurface(
                ship.circuit.origin(), ship.generation, local, hit.getDirection());
            best = new LunarShips.HullHit(ship.circuit.identity(), point, new Vec3(rotated.x(), rotated.y(), rotated.z()),
                hit.getBlockPos(), surface);
        }
        return Optional.ofNullable(best);
    }

    static boolean hasHullAbove(ServerLevel level, Vec3 position, UUID ignored) {
        for (var ship : ShipServer.ships(level)) {
            if (ship.save == null || ship.circuit.identity().equals(ignored)) continue;
            var bounds = ship.pose.worldBounds(ship.layout.bounds());
            if (position.x < bounds.minX || position.x >= bounds.maxX || position.z < bounds.minZ
                    || position.z >= bounds.maxZ || position.y >= bounds.maxY) continue;
            var end = new Vec3(position.x, bounds.maxY + 1, position.z);
            var column = new ClipContext(position, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE,
                    CollisionContext.empty()) {
                @Override
                public VoxelShape getBlockShape(BlockState state, BlockGetter getter, BlockPos pos) {
                    return Shapes.block();
                }
            };
            if (ship.layout.clipLocal(column, ship.pose.toLocal(position), ship.pose.toLocal(end)) != null) {
                return true;
            }
        }
        return false;
    }
}
