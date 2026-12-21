package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;

final class TurretCombat {
    private static final int RANGE = 48;
    private static final Outcome IDLE = new Outcome(0, 0, false);
    record Outcome(float heading, float elevation, boolean fired) {}
    private record Candidate(UUID id, Vec3 point, LivingEntity mob, int priority) {}
    // Shared on the server thread. Snapshots hold only IDs and coordinates, never a level.
    private record Hulls(long tick, java.util.Map<UUID, Vec3> centers) {}
    private static final java.util.Map<ServerLevel, Hulls> SNAPSHOTS = new java.util.WeakHashMap<>();

    private static java.util.Map<UUID, Vec3> centers(ServerLevel world) {
        var snapshot = SNAPSHOTS.get(world);
        if (snapshot == null || snapshot.tick != world.getGameTime()) {
            snapshot = new Hulls(world.getGameTime(), LunarShips.hullCenters(world));
            SNAPSHOTS.put(world, snapshot);
        }
        return snapshot.centers;
    }

    private UUID focused;
    private long since;

    void reset() { focused = null; }

    static boolean hostile(UUID home, UUID other, NationSavedData.DiplomacyRelation relation) {
        return home != null && other != null && !home.equals(other)
                && relation == NationSavedData.DiplomacyRelation.HOSTILE;
    }

    private void warn(ServerLevel world, ServerPlayer player, Vec3 origin, boolean selected) {
        player.displayClientMessage(MoveEarthMessage.warning(Component.translatable(
                selected ? "turret.moveearth_addtional.target" : "turret.moveearth_addtional.zone",
                Mth.floor(origin.x), Mth.floor(origin.z), RANGE)), true);
        for (int i = 0; i < 48; i++) {
            double angle = i * Math.PI / 24;
            world.sendParticles(player, ParticleTypes.FLAME, true, origin.x + RANGE * Math.cos(angle),
                    player.getY() + .3, origin.z + RANGE * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    Outcome step(ServerLevel world, BlockPos root, Direction facing, ServerPlayer actor, UUID nation,
                 CannonDesign design, net.minecraft.world.item.ItemStack rounds, boolean ready) {
        var nations = NationSavedData.get(world.getServer());
        var current = nations.nationIdFor(actor.getUUID()).orElse(null);
        if (!java.util.Objects.equals(current, nation)
                || ConduitNetwork.of(world).ownerAt(root).filter(id -> !id.equals(nation)).isPresent()) {
            reset();
            return IDLE;
        }
        var origin = Vec3.atCenterOf(root).add(0, 1.2, 0);
        var candidates = new ArrayList<Candidate>();
        long now = world.getGameTime();
        boolean remind = Math.floorMod(now + root.asLong(), 40) == 0;
        if (nation != null) {
            var vehicles = VehicleSavedData.get(world.getServer());
            var dimension = world.dimension().location();
            for (var entry : centers(world).entrySet()) {
                var center = entry.getValue();
                if (center.distanceToSqr(origin) > RANGE * RANGE) continue;
                var id = entry.getKey();
                var core = vehicles.onBody(dimension, id).orElse(null);
                UUID other;
                if (core != null) {
                    if (core.health() <= 0) continue;
                    other = core.nationId();
                } else {
                    // Multiple registered cores have no unique authority. Only unregistered
                    // hulls can inherit the pilot's nation, as in FleetContacts.
                    if (vehicles.hasCoreOnBody(dimension, id)) continue;
                    other = null;
                    for (var pilot : world.players()) {
                        if (pilot.getVehicle() instanceof FlightSeat seat && id.equals(seat.ship)) {
                            other = nations.nationIdFor(pilot.getUUID()).orElse(null);
                            break;
                        }
                    }
                }
                if (hostile(nation, other, nations.relation(nation, other))
                        || IslandSiegeBattle.opposingSides(world, root, nation, other))
                    candidates.add(new Candidate(id, center, null, 0));
            }
            for (var player : world.players()) {
                if (player == actor || player.isCreative() || player.isSpectator() || !player.isAlive()
                        || player.position().distanceToSqr(origin) > (RANGE + 8) * (RANGE + 8)) continue;
                var other = nations.nationIdFor(player.getUUID()).orElse(null);
                if (!hostile(nation, other, nations.relation(nation, other))
                        && !IslandSiegeBattle.opposingSides(world, root, nation, other)) continue;
                if (remind) warn(world, player, origin, player.getUUID().equals(focused));
                if (player.getVehicle() instanceof FlightSeat || !world.getServer().isPvpAllowed()
                        || !actor.canHarmPlayer(player)) continue;
                candidates.add(new Candidate(player.getUUID(), player.getBoundingBox().getCenter(), player, 1));
            }
        }
        for (var mob : world.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(root).inflate(RANGE),
                m -> m instanceof Enemy && m.isAlive() && m.isPickable() && !m.isAlliedTo(actor)))
            candidates.add(new Candidate(mob.getUUID(), mob.getBoundingBox().getCenter(), mob, 2));
        candidates.sort(Comparator.comparingInt(Candidate::priority).thenComparingDouble(c -> c.point.distanceToSqr(origin)));
        for (var c : candidates) {
            var delta = c.point.subtract(origin);
            double distance = delta.length();
            if (distance < 2 || distance > RANGE) continue;
            var dir = delta.normalize();
            if (FlightShotChunks.loadedDistance(origin, dir, distance, world::hasChunk) < distance) continue;
            double side = 1.501 / Math.max(Math.abs(dir.x), Math.abs(dir.z));
            double cap = (dir.y > 0 ? 1.301 : -1.701) / dir.y;
            var start = origin.add(dir.scale(dir.y == 0 ? side : Math.min(side, cap)));
            if (!Double.isFinite(start.y) || start.distanceToSqr(origin) >= distance * distance) continue;
            var hull = LunarShips.clipHulls(world, start, c.point, Set.of()).orElse(null);
            if (c.mob == null ? hull == null || !hull.ship().equals(c.id) : hull != null) continue;
            Vec3 end = hull == null ? c.point : hull.point();
            if (world.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    actor)).getType() != HitResult.Type.MISS) continue;
            var backing = hull == null ? null : LunarShips.backingBlock(world, hull.ship(), hull.localBlock()).orElse(null);
            if (c.mob == null && backing == null) continue;
            float yaw = Mth.wrapDegrees(facing.toYRot() - (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
            float elevation = (float) Math.toDegrees(Math.asin(Math.clamp(dir.y, -1., 1.)));
            if (!c.id.equals(focused)) {
                focused = c.id;
                since = now;
                for (var player : world.players()) {
                    if (player == c.mob || player.getVehicle() instanceof FlightSeat seat && c.id.equals(seat.ship))
                        warn(world, player, origin, true);
                }
            }
            if (!ready || now - since < (c.priority == 2 ? 10 : 40)) return new Outcome(yaw, elevation, false);
            var volley = new CannonVolley(world, actor);
            var kind = AmmunitionDesign.kindOf(AmmunitionDesign.fromRounds(rounds));
            CannonBallistics.resolve(world, actor, design, kind, start, start, facing, dir, volley, c.id);
            CannonEffectBroadcast.send(world, root, null, volley);
            return new Outcome(yaw, elevation, true);
        }
        reset();
        return IDLE;
    }
}
