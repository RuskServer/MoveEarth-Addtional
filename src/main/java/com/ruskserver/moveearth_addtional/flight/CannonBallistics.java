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
                     CannonDesign design, AmmunitionDesign.Kind kind, Vec3 direction, CannonVolley volley) {
        var level = frame.level();
        int length = mount.length();
        var localMuzzle = CannonAxis.muzzle(mount.rear(),mount.facing(),length,design);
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
        var endpoint = trace(level,pilot,design,kind,muzzle,dir,volley,selected,design.range());
        volley.shot(localMuzzle, facing, muzzle, endpoint, design);
    }

    static Vec3 trace(ServerLevel level, ServerPlayer pilot, CannonDesign design, AmmunitionDesign.Kind kind,
                      Vec3 muzzle, Vec3 dir, CannonVolley volley, UUID selected, double range) {
        double loaded = FlightShotChunks.loadedDistance(muzzle, dir, range, level::hasChunk);
        if (loaded <= 0) return muzzle;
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
                        .ifPresent(pos -> volley.hull(hull, pos, muzzle, design, kind, selected));
        } else if (terrain.getType() == HitResult.Type.BLOCK) {
            volley.terrain(terrain, muzzle, design, kind, selected);
        }
        return end;
    }
}
