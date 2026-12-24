package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.network.ShipPackets;
import com.ruskserver.lunar.physics.LunarPhysics;
import com.ruskserver.lunar.physics.TerrainSections;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class ServerShip {
    private static final int AIM_HISTORY = 9;
    private static int nextGeneration;

    record Motion(LunarPhysics.Vec center, LunarPhysics.Vec velocity, LunarPhysics.Vec angularVelocity, double mass) {}
    private record Result(Ship.Pose pose, Motion motion, long computeNs, boolean sleeping) {}
    record PhysicsInput(TerrainSections.Snapshot terrain, LunarPhysics.Bounds coverage) {}
    record Hold(ServerPlayer player, BlockPos cell, Vec3 anchor, double distance) {}
    record Thrust(double force, double offset, int ticks) {}
    record Input(ServerPlayer player, ShipPackets.Edit edit, Vec3 eye, Vec3 direction) {}
    record Mining(BlockPos position, BlockState state, ItemStack tool, long tick, ShipMining operation) {}

    final int generation = ++nextGeneration;
    final boolean worldPhysics;
    private final LunarPhysics physics;
    final LunarPhysics.Body hull;
    // Owned by the physics worker, as is the physics world.
    private Map<LunarPhysics.Cell, Double> previousTerrain = Map.of();
    private Map<LunarPhysics.Cell, List<LunarPhysics.Collider>> previousTerrainShapes = Map.of();
    private LunarPhysics.Body terrainBody;
    final TerrainSections.Capture terrainCapture = new TerrainSections.Capture();
    private PhysicsInput lastSoloInput;
    Ship.Pose pose;
    Ship.Pose previousPose;
    Motion motion;
    final Map<Long, Ship.Pose> aimedPoses = new LinkedHashMap<>();
    private CompletableFuture<List<Result>> pending;
    private int pendingIndex;
    final Map<ServerPlayer, Input> queued = new LinkedHashMap<>();
    final Map<BlockPos, BlockState> fractures = new LinkedHashMap<>();
    ShipLayout staged;
    long captureNs, computeNs, frame;
    long massRevision;
    long lastNearbyTick;
    boolean unloading;
    boolean sleeping;
    int boost;
    Thrust thrust;
    int cacheHits, cacheMisses;
    Hold hold;
    boolean brake;
    ShipLayout layout;
    final ShipyardCircuit circuit;
    final LunarShipData save;
    final Map<ServerPlayer, ShipLayout> sentLayouts = new IdentityHashMap<>();
    final Map<ServerPlayer, Map<BlockPos, CompoundTag>> sentTiles = new IdentityHashMap<>();
    Map<BlockPos, CompoundTag> tiles = Map.of();
    final Map<ServerPlayer, Mining> mining = new IdentityHashMap<>();
    final Map<ServerPlayer, Long> lastEdit = new IdentityHashMap<>();

    ServerShip(Ship.Pose initial, ShipyardCircuit circuit, boolean worldPhysics,
         LunarShipData save) {
        this.circuit = circuit;
        this.worldPhysics = worldPhysics;
        this.save = save;
        int contactPhase = circuit.slot();
        physics = worldPhysics ? LunarPhysics.withRestingSleep(new LunarPhysics.Vec(0, -9.8, 0), contactPhase)
            : new LunarPhysics(LunarPhysics.Vec.ZERO);
        layout = circuit.snapshot();
        var blocks = layout.physicsBlocks();
        if (!blocks.hasCollision()) throw new IllegalArgumentException("A Lunar hull needs at least one collision shape");
        massRevision = LunarShipService.massRevision(circuit);
        hull = new LunarPhysics.Body(false, new LunarPhysics.Vec(initial.x(), initial.y(), initial.z()),
            initial.rotation(), blocks.cells(), blocks.partial());
        if (!worldPhysics) hull.constrainToHorizontal();
        physics.add(hull);
        pose = readPose();
        previousPose = pose;
        motion = readMotion();
        aimedPoses.put(0L, pose);
    }

    void checkpoint() {
        if (save != null) {
            save.setShip(circuit.slot(), new LunarShipData.SavedShip(circuit.slot(), circuit.identity(), pose, motion.velocity(),
                motion.angularVelocity(), worldPhysics, pose.worldBounds(layout.bounds())));
        }
    }

    void destroy() {
        circuit.close();
        if (save != null) save.setShip(circuit.slot(), null);
    }

    void schedulePhysics(PhysicsInput input, Executor executor) {
        boolean unchanged = lastSoloInput != null && input.terrain().cells() == lastSoloInput.terrain().cells()
            && input.coverage().equals(lastSoloInput.coverage());
        lastSoloInput = input;
        pendingIndex = 0;
        if (unchanged && hull.isSleeping() && input.terrain().water().isEmpty()) {
            pending = CompletableFuture.completedFuture(List.of(new Result(pose, motion, 0, true)));
            return;
        }
        pending = CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            hull.setJointed(false);
            updateTerrain(input);
            for (int i = 0; i < 6; i++) {
                physics.applyWater(hull);
                physics.step();
                if (hull.isSleeping()) break;
            }
            return List.of(result(start));
        }, executor);
    }

    static void scheduleJointedPhysics(Map<ServerShip, PhysicsInput> inputs, List<LunarPhysics.Hinge> hinges,
                                       Executor executor) {
        var ships = List.copyOf(inputs.keySet());
        ships.forEach(ship -> ship.lastSoloInput = null);
        var run = CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            inputs.forEach((ship, input) -> {
                ship.hull.setJointed(true);
                ship.updateTerrain(input);
            });
            for (int step = 0; step < 6; step++) {
                for (ServerShip ship : ships) ship.physics.applyWater(ship.hull);
                for (var hinge : hinges) hinge.prepare();
                for (int iteration = 0; iteration < 8; iteration++) {
                    for (var hinge : hinges) hinge.solve();
                }
                for (var ship : ships) ship.physics.step();
            }
            return ships.stream().map(ship -> ship.result(start)).toList();
        }, executor);
        for (int index = 0; index < ships.size(); index++) {
            var ship = ships.get(index);
            ship.pendingIndex = index;
            ship.pending = run;
        }
    }

    private void updateTerrain(PhysicsInput input) {
        var terrain = input.terrain();
        var obstacles = terrain.cells();
        physics.setWaterSamples(terrain.water());
        physics.setAvailableTerrain(input.coverage());
        if (!previousTerrain.equals(obstacles) || !previousTerrainShapes.equals(terrain.partial())) {
            if (terrainBody != null) physics.remove(terrainBody);
            terrainBody = obstacles.isEmpty() ? null : new LunarPhysics.Body(true, LunarPhysics.Vec.ZERO,
                LunarPhysics.Rotation.IDENTITY, obstacles, terrain.partial());
            if (terrainBody != null) physics.add(terrainBody);
            previousTerrain = obstacles;
            previousTerrainShapes = terrain.partial();
        }
    }

    private Result result(long start) {
        return new Result(readPose(), readMotion(), System.nanoTime() - start, hull.isSleeping());
    }

    private Ship.Pose readPose() {
        LunarPhysics.Vec origin = hull.toWorld(LunarPhysics.Vec.ZERO);
        return new Ship.Pose(origin.x(), origin.y(), origin.z(), hull.rotation());
    }

    Motion readMotion() {
        return new Motion(hull.center(), hull.velocity(), hull.angularVelocity(), hull.mass());
    }

    CompletableFuture<?> job() {
        return pending;
    }

    void awaitPhysics() {
        if (pending != null) pending.join();
    }

    void stageMooring(LunarPhysics.Vec origin, LunarPhysics.Rotation rotation) {
        hold = null;
        hull.setGripped(false);
        hull.anchor(origin, rotation);
        lastSoloInput = null;
        pendingIndex = 0;
        pending = CompletableFuture.completedFuture(List.of(new Result(readPose(), readMotion(), 0, true)));
    }

    // Discontinuous pose change. Do not feed a world-sized sweep to ShipMotion.
    void translateInstantly(BlockPos offset) {
        hull.translate(new LunarPhysics.Vec(offset.getX(), offset.getY(), offset.getZ()));
        previousPose = pose = readPose();
        motion = readMotion();
        hold = null;
        lastSoloInput = null;
        queued.clear();
        mining.clear();
        aimedPoses.clear();
        aimedPoses.put(++frame, pose);
        checkpoint();
    }

    void stageVerticalRecovery(double dy) {
        hull.translate(new LunarPhysics.Vec(0, dy, 0));
        hull.restoreMotion(LunarPhysics.Vec.ZERO, LunarPhysics.Vec.ZERO);
        staged = layout;
        pendingIndex = 0;
        pending = CompletableFuture.completedFuture(List.of(new Result(readPose(), readMotion(), 0, false)));
    }

    Ship.Transit advance(Double limit) {
        if (pending == null || !pending.isDone()) return null;
        Result result = pending.join().get(pendingIndex);
        computeNs = result.computeNs;
        sleeping = result.sleeping;
        pending = null;
        // Use the newly committed support for carrying, as the client does.
        Ship.State previous = new Ship.State(pose, staged);
        previousPose = pose;
        pose = result.pose;
        motion = result.motion;
        layout = staged;
        // Correct the completed solve before publishing the pose or carrying riders.
        if (limit != null) {
            var correction = HorizontalLimit.contact(pose.worldBounds(layout.bounds()), limit, motion.velocity());
            if (correction != null) {
                hull.translate(correction.offset());
                hull.setVelocity(correction.velocity());
                pose = readPose();
                motion = readMotion();
                sleeping = false;
                lastSoloInput = null;
            }
        }
        frame++;
        checkpoint();
        aimedPoses.put(frame, pose);
        aimedPoses.remove(frame - AIM_HISTORY);
        return new Ship.Transit(previous, new Ship.State(pose, layout));
    }
}
