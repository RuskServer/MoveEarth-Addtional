package com.ruskserver.moveearth_addtional.compat.vehicle;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipSnapshot;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.config.VehicleDensityConfig;
import com.ruskserver.moveearth_addtional.plant.PlantService;
import com.ruskserver.moveearth_addtional.raid.AirshipRaidManager;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class LunarHullSafety {
    private static final Map<ServerLevel, Review> LEVELS = new WeakHashMap<>();

    private record Review(Map<UUID, Long> debris, Map<UUID, LunarVoidRescuePolicy.State> recovery) {
        Review() { this(new HashMap<>(), new HashMap<>()); }
    }

    private LunarHullSafety() {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        var review = LEVELS.computeIfAbsent(level, unused -> new Review());
        var ships = LunarShips.list(level).stream().collect(Collectors.toMap(ShipSnapshot::id, Function.identity()));
        review.debris.keySet().retainAll(ships.keySet());
        review.recovery.keySet().retainAll(ships.keySet());
        if (ships.isEmpty()) return;

        var dimension = level.dimension().location();
        var vehicles = VehicleSavedData.get(level.getServer());
        var raids = AirshipRaidManager.activeRaids().stream().map(raid -> raid.shipId()).collect(Collectors.toSet());
        var protectedIds = new HashSet<UUID>();
        var occupiedIds = new HashSet<UUID>();
        var radius = VehicleDensityConfig.bodyDensityRadius();
        var index = new LunarBodyDensityIndex<UUID>(radius);
        for (var ship : ships.values()) {
            index.put(ship.id(), point(ship));
            if (vehicles.hasCoreOnBody(dimension, ship.id()) || raids.contains(ship.id())
                    || PlantService.isCargoHull(level, ship.id())) {
                protectedIds.add(ship.id());
            }
            if (level.players().stream().anyMatch(player -> !player.isSpectator()
                    && ship.worldBounds().distanceToSqr(player.position()) <= 32 * 32)) occupiedIds.add(ship.id());
        }

        var reviewed = new HashSet<UUID>();
        var warnings = new HashMap<net.minecraft.server.level.ServerPlayer, Integer>();
        int removed = 0;
        long now = level.getGameTime();
        int max = VehicleDensityConfig.bodyDensityMax();
        boolean cleanup = VehicleDensityConfig.bodyDensityEnabled() && VehicleDensityConfig.CLEANUP.get();
        var hinged = new HashSet<UUID>();
        for (var hinge : LunarShips.listHinges(level)) {
            hinged.add(hinge.firstShip());
            hinged.add(hinge.secondShip());
        }
        for (var ship : ships.values()) {
            if (!reviewed.add(ship.id())) continue;
            var connected = hinged.contains(ship.id()) ? LunarShips.connectedShips(level, ship.id()) : Set.of(ship.id());
            reviewed.addAll(connected);
            var root = connected.stream().min(UUID::compareTo).orElse(ship.id());
            boolean protectedHull = connected.stream().anyMatch(protectedIds::contains);
            boolean occupied = connected.stream().anyMatch(occupiedIds::contains);
            if ((protectedHull || occupied) && S2TerritoryConfig.lunarVoidFailsafeEnabled())
                recover(level, review, ships, connected, root, now);
            if (!cleanup || ships.size() <= max) continue;
            int nearby = connected.stream().map(ships::get).filter(java.util.Objects::nonNull)
                    .mapToInt(body -> index.count(point(body), max + 1)).max().orElse(0);
            boolean hasUnregisteredCore = nearby > max && !protectedHull && connected.size() == 1
                    && ship.blocks().values().stream().anyMatch(state -> state.is(ModBlocks.VEHICLE_CORE.get()));
            var decision = LunarDebrisCleanupPolicy.review(protectedHull || occupied || connected.size() != 1 || hasUnregisteredCore,
                    nearby, max, now, review.debris.get(root), VehicleDensityConfig.CLEANUP_GRACE.get() * 20L);
            switch (decision.action()) {
                case KEEP -> review.debris.remove(root);
                case WARN -> {
                    review.debris.put(root, now);
                    for (var player : level.players()) {
                        if (ship.worldBounds().distanceToSqr(player.position()) <= radius * radius)
                            warnings.merge(player, 1, Integer::sum);
                    }
                }
                case WAIT -> { }
                case REMOVE -> {
                    if (removed < 2 && LunarShips.remove(level, root)) {
                        removed++;
                        review.debris.remove(root);
                        index.remove(root);
                    }
                }
            }
        }
        warnings.forEach((player, count) -> player.sendSystemMessage(MoveEarthMessage.warning(
                LunarSafetyMessages.component(LunarSafetyMessageCatalog.Message.DEBRIS_WARNING,
                        player, count, VehicleDensityConfig.CLEANUP_GRACE.get()))));
    }

    private static void recover(ServerLevel level, Review review, Map<UUID, ShipSnapshot> ships,
                                Set<UUID> connected, UUID root, long now) {
        var bounds = connected.stream().map(ships::get).filter(java.util.Objects::nonNull)
                .map(ShipSnapshot::worldBounds).reduce(net.minecraft.world.phys.AABB::minmax).orElse(null);
        if (bounds == null) return;
        var state = LunarVoidRescuePolicy.observe(review.recovery.getOrDefault(root, LunarVoidRescuePolicy.State.EMPTY),
                now, bounds.minY >= level.getMinBuildHeight(), S2TerritoryConfig.lunarRescueRearmTicks());
        if (state.attempts() == 0) review.recovery.remove(root);
        else review.recovery.put(root, state);

        if (!LunarVoidFailsafePolicy.shouldRescue(bounds.minY, level.getMinBuildHeight(), S2TerritoryConfig.lunarVoidTriggerDepth())
                || !LunarVoidRescuePolicy.mayAttempt(state, now, S2TerritoryConfig.lunarRescueMaxAttempts(),
                        S2TerritoryConfig.lunarRescueCooldownTicks())) return;

        int minX = (int) Math.floor(bounds.minX), maxX = (int) Math.floor(bounds.maxX);
        int minZ = (int) Math.floor(bounds.minZ), maxZ = (int) Math.floor(bounds.maxZ);
        if ((long) (maxX - minX + 1) * (maxZ - minZ + 1) > 16_384) return;
        int surface = level.getMinBuildHeight();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!level.hasChunkAt(new BlockPos(x, surface, z))) return;
                surface = Math.max(surface, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
            }
        }
        double dy = LunarVoidFailsafePolicy.verticalDisplacement(bounds.minY, surface, S2TerritoryConfig.lunarRescueClearance());
        review.recovery.put(root, LunarVoidRescuePolicy.attempted(state, now));
        if (LunarShips.liftConnected(level, root, dy)) {
            Moveearth_addtional.LOGGER.warn("Recovered {} connected Lunar hulls in {}", connected.size(), level.dimension().location());
            var recovered = bounds.move(0, dy, 0);
            for (var player : level.players()) {
                if (recovered.distanceToSqr(player.position()) <= 32 * 32)
                    player.sendSystemMessage(MoveEarthMessage.warning(LunarSafetyMessages.component(
                            LunarSafetyMessageCatalog.Message.VOID_RESCUED, player)));
            }
        }
    }

    private static LunarBodyDensityPolicy.Point point(ShipSnapshot ship) {
        var origin = ship.transform().origin();
        return new LunarBodyDensityPolicy.Point(origin.x, origin.z);
    }
}
