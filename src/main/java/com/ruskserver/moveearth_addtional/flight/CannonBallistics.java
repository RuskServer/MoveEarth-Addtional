package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController;
import com.ruskserver.lunar.api.LunarShips;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.UUID;

final class CannonBallistics {
    private CannonBallistics() {}

    static void fire(LunarForceController.Frame frame, ServerPlayer pilot, FlightArmament.Mount mount,
                     CannonDesign design, AmmunitionDesign.Kind kind, Vec3 axis, Vec3 direction, CannonVolley volley) {
        var level = frame.level();
        int length = mount.length();
        var localMuzzle = Vec3.atCenterOf(mount.rear()).add(0, design.boreHeight() - .5, 0).add(axis.scale(length - .48));
        var muzzle = frame.transform().toWorld(localMuzzle);
        resolve(level, pilot, design, kind, localMuzzle, muzzle, mount.facing(), direction, volley, null);
    }

    /** Automated mounts may only affect the selected entity or hull, never incidental bystanders. */
    static void resolve(ServerLevel level, ServerPlayer pilot, CannonDesign design, AmmunitionDesign.Kind kind,
                        Vec3 localMuzzle, Vec3 muzzle, Direction facing, Vec3 direction,
                        CannonVolley volley, UUID selected) {
        double spread = design.spread();
        var dir = direction.add(level.random.nextGaussian() * spread,
                level.random.nextGaussian() * spread, level.random.nextGaussian() * spread).normalize();
        double loaded = FlightShotChunks.loadedDistance(muzzle, dir, design.range(), level::hasChunk);
        if (loaded <= 0) {
            volley.shot(localMuzzle, facing, muzzle, muzzle, design);
            return;
        }
        var end = muzzle.add(dir.scale(loaded));
        var terrain = level.clip(new ClipContext(muzzle, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pilot));
        if (terrain.getType() != HitResult.Type.MISS) end = terrain.getLocation();
        var hull = LunarShips.clipHulls(level, muzzle, end, Set.of()).orElse(null);
        if (hull != null) end = hull.point();

        LivingEntity victim = null;
        double nearest = muzzle.distanceToSqr(end);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(muzzle, end).inflate(1),
                candidate -> candidate != pilot && candidate.isAlive() && candidate.isPickable() && !candidate.isSpectator())) {
            var hit = entity.getBoundingBox().clip(muzzle, end).orElse(null);
            if (hit == null) continue;
            double distance = muzzle.distanceToSqr(hit);
            if (distance >= nearest) continue;
            nearest = distance;
            victim = entity;
        }
        if (victim != null) {
            end = muzzle.add(dir.scale(Math.sqrt(nearest)));
            if (selected == null || selected.equals(victim.getUUID()))
                volley.entity(victim, muzzle, end, design);
        } else if (hull != null) {
            if (selected == null || selected.equals(hull.ship()))
                LunarShips.backingBlock(level, hull.ship(), hull.localBlock())
                        .ifPresent(pos -> volley.hull(hull, pos, muzzle, design, kind));
        } else if (terrain.getType() == HitResult.Type.BLOCK) {
            volley.terrain(terrain, muzzle, design, kind, selected != null);
        }
        volley.shot(localMuzzle, facing, muzzle, end, design);
    }
}
