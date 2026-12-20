package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ShipPlacementCollision {
    private static final Vec3[] WORLD_AXES = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};

    private ShipPlacementCollision() {}

    static boolean blocked(ServerLevel level, ShipyardCircuit own, Ship.Pose pose, AABB local, boolean solid) {
        AABB world = pose.worldBounds(local).inflate(1e-6);
        Box placed = Box.of(local, pose);
        if (worldBlocked(level, world, placed, solid)) return true;
        for (ServerShip ship : ShipServer.ships(level)) {
            boolean ownHull = own != null ? ship.circuit == own : ship.pose == pose;
            if (!ownHull && hullBlocked(new Ship.State(ship.pose, ship.layout), world, placed)) return true;
        }
        return false;
    }

    /** Shared terrain and entity clearance check for a client placement preview. */
    public static boolean worldBlocked(Level level, Ship.Pose pose, AABB local, boolean solid) {
        return worldBlocked(level, pose.worldBounds(local).inflate(1e-6), Box.of(local, pose), solid);
    }

    private static boolean worldBlocked(Level level, AABB world, Box placed, boolean solid) {
        for (var shape : level.getBlockCollisions(null, world)) {
            for (AABB box : shape.toAabbs()) {
                if (placed.overlaps(Box.of(box, null), ShipRay.CONTACT_TOLERANCE)) return true;
            }
        }
        if (solid) {
            for (var shape : level.getEntityCollisions(null, world)) {
                for (AABB box : shape.toAabbs()) {
                    if (placed.overlaps(Box.of(box, null))) return true;
                }
            }
            for (var player : level.players()) {
                if (!player.isSpectator() && player.getBoundingBox().intersects(world)
                    && placed.overlaps(Box.of(player.getBoundingBox(), null))) return true;
            }
        }
        return false;
    }

    public static boolean hullBlocked(Ship.State other, Ship.Pose pose, AABB local) {
        return hullBlocked(other, pose.worldBounds(local).inflate(1e-6), Box.of(local, pose));
    }

    private static boolean hullBlocked(Ship.State other, AABB world, Box placed) {
        var pose = other.pose();
        var layout = other.layout();
        if (!pose.worldBounds(layout.bounds().inflate(2)).intersects(world)) return false;
        AABB region = pose.localBounds(world).inflate(2);
        // A placement check covers only a few cells, even when the neighboring hull is large.
        var from = BlockPos.containing(region.minX, region.minY, region.minZ);
        var to = BlockPos.containing(Math.nextDown(region.maxX), Math.nextDown(region.maxY), Math.nextDown(region.maxZ));
        for (var cell : BlockPos.betweenClosed(from, to)) {
            var state = layout.blocks().get(cell);
            if (state == null) continue;
            var shape = layout.physicalShape(cell, state);
            for (AABB box : shape.toAabbs()) {
                if (placed.overlaps(Box.of(box.move(cell), pose))) return true;
            }
        }
        return false;
    }

    private record Box(Vec3 center, double[] half, Vec3[] axes) {
        static Box of(AABB shape, Ship.Pose pose) {
            Vec3 center = shape.getCenter();
            double[] half = {shape.getXsize() * .5, shape.getYsize() * .5, shape.getZsize() * .5};
            if (pose == null) return new Box(center, half, WORLD_AXES);
            Vec3[] axes = {pose.axis(LunarPhysics.X_AXIS),
                pose.axis(LunarPhysics.Y_AXIS),
                pose.axis(LunarPhysics.Z_AXIS)};
            return new Box(pose.toWorld(center.x, center.y, center.z), half, axes);
        }

        boolean overlaps(Box other) {
            return overlaps(other, 1e-6);
        }

        boolean overlaps(Box other, double tolerance) {
            Vec3 delta = other.center.subtract(center);
            for (Vec3 axis : axes) if (separated(other, delta, axis, tolerance)) return false;
            for (Vec3 axis : other.axes) if (separated(other, delta, axis, tolerance)) return false;
            for (Vec3 a : axes) for (Vec3 b : other.axes) {
                Vec3 cross = a.cross(b);
                if (cross.lengthSqr() > 1e-12 && separated(other, delta, cross.normalize(), tolerance)) return false;
            }
            return true;
        }

        private boolean separated(Box other, Vec3 delta, Vec3 axis, double tolerance) {
            // Keep thin collision shapes solid when the resting tolerance exceeds their thickness.
            double skin = Math.min(tolerance, Math.min(radius(axis), other.radius(axis)) * .25);
            return Math.abs(delta.dot(axis)) >= radius(axis) + other.radius(axis) - skin;
        }

        private double radius(Vec3 axis) {
            return Math.abs(axis.dot(axes[0])) * half[0] + Math.abs(axis.dot(axes[1])) * half[1]
                + Math.abs(axis.dot(axes[2])) * half[2];
        }
    }
}
