package com.ruskserver.lunar.ship;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The same reach and obstruction query for rendered targeting and server edits. */
public final class ShipRay {
    // The resting solver permits 0.002 blocks of contact penetration.
    static final double CONTACT_TOLERANCE = .004;
    private final Player player;
    private final Vec3 eye;
    private final Vec3 end;
    private final double visibleDistanceSquared;
    private final ClipContext.Fluid fluid;

    public ShipRay(Player player, Vec3 eye, Vec3 destination, boolean fluid) {
        this.player = player;
        this.eye = eye;
        this.fluid = fluid ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE;
        var terrain = player.level().clip(new ClipContext(eye, destination, ClipContext.Block.OUTLINE, this.fluid, player));
        end = destination;
        double reach = eye.distanceTo(destination);
        double limit = reach;
        if (reach > 0 && terrain.getType() != HitResult.Type.MISS) {
            // Solver penetration is measured perpendicular to the terrain face. At a
            // shallow viewing angle the same depth spans a longer segment of the ray.
            Vec3 direction = destination.subtract(eye).scale(1.0 / reach);
            double incidence = Math.abs(direction.get(terrain.getDirection().getAxis()));
            double allowance = CONTACT_TOLERANCE / Math.max(0.1, incidence);
            limit = Math.min(reach, eye.distanceTo(terrain.getLocation()) + allowance);
        }
        visibleDistanceSquared = limit * limit;
    }

    public BlockHitResult hit(ShipLayout layout, Ship.Pose pose) {
        Vec3 from = pose.toLocal(eye);
        Vec3 to = pose.toLocal(end);
        var collision = new Ship.LocalCollisionContext(player,
            pose.toLocal(eye.subtract(0, player.getEyeHeight(), 0)).y + layout.origin().getY());
        var context = new ClipContext(from, to, ClipContext.Block.OUTLINE, fluid, collision);
        var hit = layout.clipOutline(context, from, to);
        // Clip the whole local ray first so a face flush with terrain can still be found at the endpoint.
        return hit != null && distanceSquared(pose, hit) <= visibleDistanceSquared ? hit : null;
    }

    public double distanceSquared(Ship.Pose pose, BlockHitResult hit) {
        return eye.distanceToSqr(worldPoint(pose, hit));
    }

    static Vec3 worldPoint(Ship.Pose pose, BlockHitResult hit) {
        Vec3 point = hit.getLocation();
        return pose.toWorld(point.x, point.y, point.z);
    }
}
