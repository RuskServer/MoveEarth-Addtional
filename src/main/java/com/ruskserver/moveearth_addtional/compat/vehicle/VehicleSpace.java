package com.ruskserver.moveearth_addtional.compat.vehicle;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/** Coordinates and ownership shared by land rules and Lunar vehicles. */
public final class VehicleSpace {
    private VehicleSpace() {}

    public static Vec3 worldPosition(Level level, Vec3 position) {
        return LunarShips.projectBacking(level, position).orElse(position);
    }

    public static Vec3 worldPosition(Entity entity) {
        return worldPosition(entity.level(), entity.position());
    }

    public static BlockPos worldPos(Level level, BlockPos position) {
        return BlockPos.containing(worldPosition(level, Vec3.atCenterOf(position)));
    }

    public static double distanceSquared(ServerLevel level, Entity entity, BlockPos position) {
        return worldPosition(entity).distanceToSqr(worldPosition(level, Vec3.atCenterOf(position)));
    }

    public static boolean isStandingOnVehicle(ServerLevel level, ServerPlayer player) {
        var feet = player.position();
        return LunarShips.clipHulls(level, feet.add(0, 0.1, 0), feet.add(0, -0.25, 0), java.util.Set.of()).isPresent();
    }

    public static boolean isOnVehicle(Level level, BlockPos position) {
        return level instanceof ServerLevel server
                ? LunarShips.shipAtBacking(server, position).isPresent()
                : LunarShips.projectBacking(level, Vec3.atCenterOf(position)).isPresent();
    }

    public static Optional<AABB> overlappingHull(ServerLevel level, AABB volume) {
        return LunarShips.findOverlappingHull(level, volume);
    }

    public static boolean isBackingChunk(ServerLevel level, int chunkX, int chunkZ) {
        return LunarShips.isBackingChunk(level, chunkX, chunkZ);
    }

    public static VehicleSavedData.VehicleRecord vehicleAt(ServerLevel level, BlockPos position) {
        var saved = VehicleSavedData.get(level.getServer());
        var core = saved.at(level.dimension().location(), position).orElse(null);
        if (core != null) return core;
        return movingVehicleAt(level, position).orElse(null);
    }

    public static Optional<VehicleSavedData.VehicleRecord> movingVehicleAt(ServerLevel level, BlockPos position) {
        var body = LunarShips.shipAtBacking(level, position);
        if (body.isPresent()) {
            var vehicles = VehicleSavedData.get(level.getServer());
            var dimension = level.dimension().location();
            var direct = vehicles.onBody(dimension, body.get());
            if (direct.isPresent() || vehicles.hasCoreOnBody(dimension, body.get())) return direct;
            VehicleSavedData.VehicleRecord governing = null;
            for (UUID connected : LunarShips.connectedShips(level, body.get())) {
                if (!vehicles.hasCoreOnBody(dimension, connected)) continue;
                var candidate = vehicles.onBody(dimension, connected);
                if (candidate.isEmpty() || governing != null) return Optional.empty();
                governing = candidate.get();
            }
            return Optional.ofNullable(governing);
        }
        return Optional.empty();
    }

    public static UUID bodyAt(ServerLevel level, BlockPos position) {
        return LunarShips.shipAtBacking(level, position).orElse(null);
    }

    public static Vec3 inBackingFrame(ServerLevel level, BlockPos reference, Vec3 worldPosition) {
        return LunarShips.toBacking(level, reference, worldPosition).orElse(worldPosition);
    }

    public static boolean mayBindPlacedCore(ServerLevel level, BlockPos position, UUID nation) {
        var lunar = LunarShips.shipAtBacking(level, position);
        if (lunar.isPresent()) {
            var vehicles = VehicleSavedData.get(level.getServer());
            var connected = LunarShips.connectedShips(level, lunar.get());
            return !connected.isEmpty()
                    && connected.stream().noneMatch(body -> vehicles.hasCoreOnBody(level.dimension().location(), body));
        }
        return true;
    }

    public static VehicleSavedData.VehicleRecord bindPlacedCore(ServerLevel level, BlockPos position,
                                                                 VehicleSavedData.VehicleRecord record) {
        var lunar = LunarShips.shipAtBacking(level, position);
        if (lunar.isPresent()) {
            return VehicleSavedData.get(level.getServer()).move(record.id(), level.dimension().location(),
                    position, lunar.get());
        }
        return record;
    }

    public static VehicleSavedData.VehicleRecord relocateCore(ServerLevel level, BlockPos position,
                                                               VehicleSavedData.VehicleRecord record) {
        return VehicleSavedData.get(level.getServer()).move(record.id(), level.dimension().location(),
                position, bodyAt(level, position));
    }

    public static void forEachNearbyReinforcement(ServerPlayer player, UUID nation, ReinforcementSavedData data,
                                                  java.util.function.Consumer<ReinforcementSavedData.LocatedEntry> consumer) {
        var level = player.serverLevel();
        var viewer = worldPosition(player);
        int count = 0;
        for (var ship : LunarShips.list(level)) {
            if (ship.worldBounds().distanceToSqr(viewer) > 68 * 68) continue;
            if (ship.blocks().isEmpty()) continue;
            var block = ship.blocks().keySet().iterator().next();
            var stored = LunarShips.backingBlock(level, ship.id(), block).orElseThrow();
            if (movingVehicleAt(level, stored).filter(core -> nation.equals(core.nationId())).isEmpty()) continue;
            var bounds = LunarShips.backingBounds(level, ship.id()).orElseThrow();
            for (var entry : data.inside(level, bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
                if (distanceSquared(level, player, entry.pos()) > 68 * 68) continue;
                consumer.accept(entry);
                if (++count >= 8192) return;
            }
        }
    }

    public record VehicleStatistics(int connectedBodies, int reinforcedBlocks) { }

    public static VehicleStatistics statistics(ServerLevel level, BlockPos position) {
        var lunar = LunarShips.shipAtBacking(level, position);
        if (lunar.isPresent()) {
            var owner = movingVehicleAt(level, position).orElse(null);
            var data = ReinforcementSavedData.get(level);
            int hulls = 0;
            int reinforced = 0;
            for (UUID body : LunarShips.connectedShips(level, lunar.get())) {
                var stored = LunarShips.backingBlock(level, body, BlockPos.ZERO);
                if (stored.isEmpty()) continue;
                var governing = movingVehicleAt(level, stored.get()).orElse(null);
                if (owner != null && (governing == null || !owner.id().equals(governing.id()))) continue;
                var bounds = LunarShips.backingBounds(level, body).orElseThrow();
                reinforced += data.inside(level, bounds.minX(), bounds.minY(), bounds.minZ(),
                        bounds.maxX(), bounds.maxY(), bounds.maxZ()).size();
                hulls++;
            }
            return new VehicleStatistics(hulls, reinforced);
        }
        return new VehicleStatistics(1, 0);
    }

    public static UUID owningNation(ServerLevel level, BlockPos position) {
        return movingVehicleAt(level, position).map(VehicleSavedData.VehicleRecord::nationId).orElse(null);
    }
}
