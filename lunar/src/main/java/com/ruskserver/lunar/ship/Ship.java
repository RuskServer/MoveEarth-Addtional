package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Ship {
    public static final int WIDTH = 11;
    public static final int LENGTH = 7;

    public record Pose(double x, double y, double z, LunarPhysics.Rotation rotation) {
        Pose(double x, double y, double z, double yaw) {
            this(x, y, z, LunarPhysics.Rotation.around(LunarPhysics.Y_AXIS, yaw));
        }

        public double yaw() {
            var forward = rotation.rotate(LunarPhysics.X_AXIS);
            return Math.atan2(-forward.z(), forward.x());
        }

        public Vec3 toWorld(double u, double height, double v) {
            var direction = rotation.rotate(new LunarPhysics.Vec(u, height, v));
            return new Vec3(x + direction.x(), y + direction.y(), z + direction.z());
        }

        public Vec3 toLocal(Vec3 point) {
            var direction = rotation.inverse(new LunarPhysics.Vec(point.x - x, point.y - y, point.z - z));
            return new Vec3(direction.x(), direction.y(), direction.z());
        }

        public Pose interpolate(Pose next, float fraction) {
            var a = rotation;
            var b = next.rotation;
            double sign = a.w() * b.w() + a.v().dot(b.v()) < 0 ? -1 : 1;
            var orientation = new LunarPhysics.Rotation(Mth.lerp(fraction, a.w(), sign * b.w()),
                a.v().mul(1 - fraction).add(b.v().mul(sign * fraction))).normalized();
            return new Pose(Mth.lerp(fraction, x, next.x), Mth.lerp(fraction, y, next.y),
                Mth.lerp(fraction, z, next.z), orientation);
        }

        Vec3 axis(LunarPhysics.Vec axis) {
            var direction = rotation.rotate(axis);
            return new Vec3(direction.x(), direction.y(), direction.z());
        }

        boolean tilted() {
            Vec3 up = axis(LunarPhysics.Y_AXIS);
            return up.y < .999998;
        }

        AABB localBounds(AABB world) {
            Vec3 center = toLocal(world.getCenter());
            var inverse = new LunarPhysics.Rotation(rotation.w(), rotation.v().mul(-1));
            var half = extent(inverse, world.getXsize() * .5, world.getYsize() * .5, world.getZsize() * .5);
            return new AABB(center.x - half.x(), center.y - half.y(), center.z - half.z(),
                center.x + half.x(), center.y + half.y(), center.z + half.z());
        }

        public AABB worldBounds(AABB local) {
            var center = local.getCenter();
            var point = toWorld(center.x, center.y, center.z);
            var half = extent(rotation, local.getXsize() * .5, local.getYsize() * .5, local.getZsize() * .5);
            return new AABB(point.x - half.x(), point.y - half.y(), point.z - half.z(),
                point.x + half.x(), point.y + half.y(), point.z + half.z());
        }
    }

    private static LunarPhysics.Vec extent(LunarPhysics.Rotation orientation, double x, double y, double z) {
        var a = orientation.rotate(LunarPhysics.X_AXIS);
        var b = orientation.rotate(LunarPhysics.Y_AXIS);
        var c = orientation.rotate(LunarPhysics.Z_AXIS);
        return new LunarPhysics.Vec(
            Math.abs(a.x()) * x + Math.abs(b.x()) * y + Math.abs(c.x()) * z,
            Math.abs(a.y()) * x + Math.abs(b.y()) * y + Math.abs(c.y()) * z,
            Math.abs(a.z()) * x + Math.abs(b.z()) * y + Math.abs(c.z()) * z);
    }

    public record State(Pose pose, ShipLayout layout) {}
    public record Transit(State before, State after) {}

    static boolean supported(Entity entity, State shipState) {
        return shipState != null && ShipEntityCollision.supported(entity, shipState, entity.position());
    }

    static List<VoxelShape> colliders(Entity entity, State shipState, AABB box, Vec3 movement, double feet) {
        AABB sweep = box.expandTowards(movement).inflate(1e-6);
        AABB bounds = shipState.layout.bounds();
        if (!bounds.inflate(2).intersects(sweep)) return List.of();
        // Neighboring shapes such as fences may project outside their own cell.
        int minX = Math.max((int) bounds.minX, Mth.floor(sweep.minX) - 2);
        int maxX = Math.min((int) bounds.maxX - 1, Mth.floor(sweep.maxX) + 2);
        int minY = Math.max((int) bounds.minY, Mth.floor(sweep.minY) - 2);
        int maxY = Math.min((int) bounds.maxY - 1, Mth.floor(sweep.maxY) + 2);
        int minZ = Math.max((int) bounds.minZ, Mth.floor(sweep.minZ) - 2);
        int maxZ = Math.min((int) bounds.maxZ - 1, Mth.floor(sweep.maxZ) + 2);
        if (minX > maxX || minY > maxY || minZ > maxZ) return List.of();

        List<VoxelShape> shapes = new ArrayList<>();
        var context = new LocalCollisionContext(entity, feet + shipState.layout.origin().getY());
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            var state = shipState.layout.getBlockState(pos);
            if (state.isAir()) continue;
            VoxelShape shape = shipState.layout.collision(pos, context);
            if (shape.isEmpty()) continue;
            VoxelShape atPosition = shape.move(pos.getX(), pos.getY(), pos.getZ());
            if (atPosition.bounds().intersects(sweep)) shapes.add(atPosition);
        }
        return shapes;
    }

    static final class LocalCollisionContext extends EntityCollisionContext {
        LocalCollisionContext(Entity entity, double localY) {
            super(entity.isDescending(), localY,
                entity instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY,
                fluid -> entity instanceof LivingEntity living && living.canStandOnFluid(fluid), entity);
        }
    }
}
