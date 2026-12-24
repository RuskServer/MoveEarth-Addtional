package com.ruskserver.lunar.ship;

import com.mojang.logging.LogUtils;
import com.ruskserver.lunar.LunarConfig;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Holds only live physics bodies and the backing tickets for a component currently loading. */
final class ShipResidency {
    static final int HYSTERESIS_CHUNKS = 2;
    private static final int VOID_WAKE_DISTANCE = 64;
    private static final int CHECK_INTERVAL = 10;
    private static final int UNLOAD_DELAY = 100;
    private static final int LOAD_TIMEOUT = 200;
    private static final Map<ServerLevel, ShipResidency> LEVELS = new IdentityHashMap<>();
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    private record Component(List<LunarShipData.SavedShip> saved, List<ServerShip> active) {}
    private record Request(List<LunarShipData.SavedShip> ships, List<ShipyardCircuit> circuits, long startTick) {}

    private Request request;
    private final Map<UUID, Long> retryAt = new HashMap<>();
    private final List<Component> draining = new ArrayList<>();

    static ShipResidency of(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, unused -> new ShipResidency());
    }

    static void close(ServerLevel level) {
        var residency = LEVELS.remove(level);
        if (residency != null) residency.cancelRequest();
    }

    static int range(ServerLevel level) {
        var players = level.getServer().getPlayerList();
        return Math.max(Math.max(players.getViewDistance(), players.getSimulationDistance()),
                LunarConfig.shipRangeChunks());
    }

    static boolean nearby(ServerPlayer player, AABB bounds, int chunks, boolean retained) {
        if (bounds.maxY <= player.level().getMinBuildHeight()) {
            return nearVoidHull(player.position(), bounds, retained);
        }
        return withinRange(player.chunkPosition(), bounds, chunks + (retained ? HYSTERESIS_CHUNKS : 0));
    }

    static boolean nearVoidHull(net.minecraft.world.phys.Vec3 viewer, AABB bounds, boolean retained) {
        int radius = VOID_WAKE_DISTANCE + (retained ? HYSTERESIS_CHUNKS * 16 : 0);
        return bounds.distanceToSqr(viewer) <= radius * radius;
    }

    static boolean withinRange(ChunkPos viewer, AABB bounds, int chunks) {
        int minX = Mth.floor(bounds.minX) >> 4;
        int maxX = Mth.floor(Math.nextDown(bounds.maxX)) >> 4;
        int minZ = Mth.floor(bounds.minZ) >> 4;
        int maxZ = Mth.floor(Math.nextDown(bounds.maxZ)) >> 4;
        return viewer.x >= minX - chunks && viewer.x <= maxX + chunks
            && viewer.z >= minZ - chunks && viewer.z <= maxZ + chunks;
    }

    void tick(ServerLevel level, LunarShipData data) {
        long now = level.getGameTime();
        if (now % CHECK_INTERVAL == 0) update(level, data, now);
        if (request != null) {
            if (now - request.startTick() >= LOAD_TIMEOUT) {
                retry(level, now, null);
            } else if (request.circuits().stream().allMatch(ShipyardCircuit::readyToRestore)) {
                var ships = new ArrayList<ServerShip>();
                try {
                    for (int i = 0; i < request.ships().size(); i++) {
                        var saved = request.ships().get(i);
                        var circuit = request.circuits().get(i);
                        var body = new ServerShip(saved.pose(), circuit, saved.worldPhysics(), data);
                        body.hull.restoreMotion(saved.velocity(), saved.angularVelocity());
                        body.motion = body.readMotion();
                        ships.add(body);
                    }
                } catch (RuntimeException failure) {
                    retry(level, now, failure);
                    return;
                }
                request.circuits().forEach(ShipyardCircuit::finishRestore);
                request = null;
                ShipServer.addRestoredShips(level, ships);
            }
        }
        var iterator = draining.iterator();
        while (iterator.hasNext()) {
            var component = iterator.next();
            if (component.active().stream().anyMatch(ship -> ship.job() != null || !ship.fractures.isEmpty()
                || !ship.queued.isEmpty())) continue;
            if (!anyViewer(level, component.saved(), range(level), true)) {
                ShipServer.suspend(level, component.active());
            } else {
                for (var ship : component.active()) {
                    ship.unloading = false;
                    ship.lastNearbyTick = now;
                }
            }
            iterator.remove();
        }
    }

    private void update(ServerLevel level, LunarShipData data, long now) {
        retryAt.values().removeIf(expiry -> expiry <= now);
        if (request != null && !anyViewer(level, request.ships(), range(level), true))
            cancelRequest();
        var active = new HashMap<UUID, ServerShip>();
        for (var ship : ShipServer.ships(level)) {
            if (ship.save != null) {
                active.put(ship.circuit.identity(), ship);
                ship.unloading = false;
            }
        }
        draining.clear();
        if (active.isEmpty() && level.players().isEmpty()) return;
        var saved = data.ships();
        if (saved.isEmpty()) return;
        var byId = new HashMap<UUID, LunarShipData.SavedShip>();
        for (var ship : saved) byId.put(ship.identity(), ship);
        var links = new HashMap<UUID, List<UUID>>();
        for (var joint : data.joints()) {
            UUID first = joint.first().ship(), second = joint.second().ship();
            if (!byId.containsKey(first) || !byId.containsKey(second)) continue;
            links.computeIfAbsent(first, key -> new ArrayList<>()).add(second);
            links.computeIfAbsent(second, key -> new ArrayList<>()).add(first);
        }
        var visited = new HashSet<UUID>();
        int range = range(level);
        for (var root : saved) {
            if (!visited.add(root.identity())) continue;
            var component = component(root, byId, active, links, visited);
            boolean hasActive = !component.active().isEmpty();
            boolean needed = anyViewer(level, component.saved(), range, hasActive);
            if (needed) {
                for (var body : component.active()) body.lastNearbyTick = now;
                if (request == null && component.saved().size() > component.active().size()
                    && !component.saved().stream().anyMatch(ship -> retryAt.containsKey(ship.identity()))) {
                    start(level, component.saved().stream().filter(ship -> !active.containsKey(ship.identity())).toList(), now);
                }
            } else if (hasActive && component.active().stream().allMatch(body ->
                    now - body.lastNearbyTick >= UNLOAD_DELAY && body.queued.isEmpty())) {
                for (var body : component.active()) body.unloading = true;
                draining.add(component);
            }
        }
    }

    private static Component component(LunarShipData.SavedShip root, Map<UUID, LunarShipData.SavedShip> saved,
                                       Map<UUID, ServerShip> active, Map<UUID, List<UUID>> links, Set<UUID> visited) {
        var members = new ArrayList<LunarShipData.SavedShip>();
        var running = new ArrayList<ServerShip>();
        var pending = new ArrayDeque<UUID>();
        pending.add(root.identity());
        while (!pending.isEmpty()) {
            UUID id = pending.removeFirst();
            members.add(saved.get(id));
            var body = active.get(id);
            if (body != null) running.add(body);
            for (UUID neighbor : links.getOrDefault(id, List.of())) {
                if (visited.add(neighbor)) pending.addLast(neighbor);
            }
        }
        return new Component(members, running);
    }

    private static boolean anyViewer(ServerLevel level, List<LunarShipData.SavedShip> ships, int range, boolean retained) {
        for (var viewer : level.players()) {
            UUID boarded = viewer.getVehicle() == null ? null
                : ShipyardCircuit.identityAt(level, viewer.getVehicle().blockPosition());
            for (var saved : ships) {
                if (saved.identity().equals(boarded) || nearby(viewer, saved.worldBounds(), range, retained)) return true;
            }
        }
        return false;
    }

    private void start(ServerLevel level, List<LunarShipData.SavedShip> ships, long now) {
        var circuits = new ArrayList<ShipyardCircuit>();
        request = new Request(ships, circuits, now);
        try {
            for (var ship : ships) circuits.add(ShipyardCircuit.beginRestore(level, ship.identity(), ship.slot()));
        } catch (RuntimeException failure) {
            retry(level, now, failure);
        }
    }

    private void retry(ServerLevel level, long now, RuntimeException failure) {
        var ships = request.ships();
        cancelRequest();
        for (var ship : ships) retryAt.put(ship.identity(), now + LOAD_TIMEOUT);
        var ids = ships.stream().map(LunarShipData.SavedShip::identity).toList();
        if (failure == null) LOGGER.warn("Timed out loading Lunar ships {} in {}", ids, level.dimension().location());
        else LOGGER.warn("Could not load Lunar ships {} in {}", ids, level.dimension().location(), failure);
    }

    void cancelIfLoading(UUID ship) {
        if (request != null && request.ships().stream().anyMatch(saved -> saved.identity().equals(ship))) cancelRequest();
    }

    private void cancelRequest() {
        if (request == null) return;
        request.circuits().forEach(ShipyardCircuit::detach);
        request = null;
    }
}
