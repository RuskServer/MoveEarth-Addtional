package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.client.ShipClient;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

public final class ShipProjectileCollision {
    private record Anchor(BlockPos stored, Block block, Vec3 point, Vec3 direction) {}

    private static final ThreadLocal<Map<AbstractArrow, Anchor>> ANCHORS = ThreadLocal.withInitial(WeakHashMap::new);

    private ShipProjectileCollision() {}

    private static final class ShipHit extends BlockHitResult {
        final Ship.Pose pose;
        final BlockHitResult local;
        final BlockPos origin;

        ShipHit(Ship.State shipState, BlockHitResult local) {
            super(visible(shipState.pose(), local.getLocation()), local.getDirection(),
                shipState.layout().origin().offset(local.getBlockPos()), local.isInside());
            this.pose = shipState.pose();
            this.local = local;
            this.origin = shipState.layout().origin();
        }
    }

    public static BlockHitResult clip(Level level, ClipContext context, Entity entity) {
        BlockHitResult terrestrial = level.clip(context);
        if (!(entity instanceof Projectile) || entity.noPhysics) return terrestrial;
        return clipShips(level, context, terrestrial, state -> false);
    }

    public static BlockHitResult clipShips(Level level, ClipContext context, BlockHitResult terrestrial,
                                          Predicate<BlockState> passThrough) {
        Vec3 start = context.getFrom();
        Vec3 end = context.getTo();
        Vec3 terrainLimit = terrestrial.getType() == HitResult.Type.MISS ? end : terrestrial.getLocation();
        if (start.distanceToSqr(terrainLimit) < 1e-14) return terrestrial;
        AABB path = new AABB(start, terrainLimit).inflate(.001);
        var shipStates = level instanceof ServerLevel server ? ShipServer.collisionStates(server, path)
            : ShipClient.collisionStates(path);
        BlockHitResult nearest = terrestrial;
        // Clip the full segment before comparing hit distances. Shrinking the ray to the
        // terrain hit makes nearby or flush voxels disappear at the clip endpoint.
        double distance = start.distanceToSqr(terrainLimit);
        for (Ship.State shipState : shipStates) {
            if (shipState.layout().storage() == null) continue;
            var localHit = shipState.layout().clipLocal(context, shipState.pose().toLocal(start), shipState.pose().toLocal(end), passThrough);
            if (localHit == null) continue;
            double delta = start.distanceToSqr(visible(shipState.pose(), localHit.getLocation()));
            if (delta < distance) {
                distance = delta;
                nearest = new ShipHit(shipState, localHit);
            }
        }
        return nearest;
    }

    public static BlockHitResult blockCallback(BlockHitResult hit) {
        if (!(hit instanceof ShipHit ship)) return hit;
        Vec3 stored = ship.local.getLocation().add(Vec3.atLowerCornerOf(ship.origin));
        return new BlockHitResult(stored, hit.getDirection(), hit.getBlockPos(), hit.isInside());
    }

    public static void attach(AbstractArrow arrow, BlockHitResult hit) {
        if (!(hit instanceof ShipHit ship)) {
            ANCHORS.get().remove(arrow);
            return;
        }
        Vec3 direction = ship.pose.toLocal(hit.getLocation()).subtract(
            ship.pose.toLocal(hit.getLocation().subtract(arrow.getDeltaMovement()))).normalize();
        Vec3 point = ship.local.getLocation().subtract(direction.scale(.05));
        ANCHORS.get().put(arrow, new Anchor(hit.getBlockPos(), arrow.level().getBlockState(hit.getBlockPos()).getBlock(),
            point, direction));
    }

    public static boolean attached(AbstractArrow arrow) {
        return findAnchor(arrow) != null;
    }

    public static void follow(AbstractArrow arrow) {
        var anchor = ANCHORS.get().get(arrow);
        if (anchor == null) return;
        Ship.State shipState = findAnchor(arrow);
        if (shipState == null) {
            ANCHORS.get().remove(arrow);
            return;
        }
        Vec3 world = visible(shipState.pose(), anchor.point);
        Vec3 direction = visible(shipState.pose(), anchor.point.add(anchor.direction)).subtract(world);
        arrow.setPos(world);
        arrow.setDeltaMovement(Vec3.ZERO);
        arrow.setYRot((float) Math.toDegrees(Math.atan2(direction.x, direction.z)));
        arrow.setXRot((float) Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())));
    }

    private static Ship.State findAnchor(AbstractArrow arrow) {
        var anchor = ANCHORS.get().get(arrow);
        if (anchor == null) return null;
        Ship.State state = arrow.level() instanceof ServerLevel server ? ShipServer.storageState(server, anchor.stored)
            : ShipClient.storageState(anchor.stored);
        if (state == null) return null;
        BlockPos local = anchor.stored.subtract(state.layout().origin());
        return state.layout().getBlockState(local).is(anchor.block) ? state : null;
    }

    private static Vec3 visible(Ship.Pose pose, Vec3 point) {
        return pose.toWorld(point.x, point.y, point.z);
    }
}
