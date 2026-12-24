package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.api.LunarForceController.ForceSink;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;
import com.ruskserver.lunar.api.LunarBlockMass;
import com.ruskserver.lunar.api.ShipCapture;
import com.ruskserver.lunar.api.ShipHinge;
import com.ruskserver.lunar.api.ShipSnapshot;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.lunar.physics.LunarPhysics;
import com.ruskserver.lunar.ship.LunarShipData.Endpoint;
import com.ruskserver.lunar.ship.LunarShipData.Joint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Internal bridge from the public API to the ship registry and physics lifecycle. */
public final class LunarShipService {
    private static final List<com.ruskserver.lunar.api.LunarForceController> CONTROLLERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void registerForceController(com.ruskserver.lunar.api.LunarForceController controller) {
        CONTROLLERS.add(Objects.requireNonNull(controller));
    }

    private static final List<com.ruskserver.lunar.api.LunarMooring> MOORINGS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void registerMooring(com.ruskserver.lunar.api.LunarMooring mooring) {
        MOORINGS.add(Objects.requireNonNull(mooring));
    }

    static boolean moored(ServerLevel level, ServerShip ship) {
        if (ship.save == null || !ship.worldPhysics || MOORINGS.isEmpty()) return false;
        UUID id = ship.circuit.identity();
        for (var mooring : MOORINGS) {
            var target = mooring.anchor(level, id, ship.circuit.origin(), ship.staged.blocks(), transform(ship));
            if (target == null) continue;
            for (var joint : ship.save.joints()) if (joint.connects(id)) return false;
            ship.stageMooring(physics(target.origin()), new LunarPhysics.Rotation(target.qw(),
                    new LunarPhysics.Vec(target.qx(), target.qy(), target.qz())));
            return true;
        }
        return false;
    }

    static void driveControllers(ServerLevel level, ServerShip ship) {
        if (ship.save == null || !ship.worldPhysics || ship.hold != null) return;
        var id = ship.circuit.identity();
        for (var controller : CONTROLLERS) {
            if (!controller.active(level, id, ship.staged.blocks())) continue;
            var transform = transform(ship);
            var center = transform.toLocal(minecraft(ship.hull.center()));
            var frame = new com.ruskserver.lunar.api.LunarForceController.Frame(level, id, transform,
                    ship.circuit.origin(), ship.generation, ship.staged.blocks(), center, minecraft(ship.hull.velocity()),
                    minecraft(ship.hull.angularVelocity()), ship.hull.mass(),
                    acceleration -> minecraft(ship.hull.torqueForAngularAcceleration(physics(acceleration))),
                    torque -> minecraft(ship.hull.inverseInertia(physics(torque))), ship.hull.isGrounded(), ship.massRevision,
                    pos -> ship.hull.blockMass(new LunarPhysics.Cell(pos.getX(), pos.getY(), pos.getZ())),
                    pos -> {
                        var state = ship.staged.blocks().get(pos);
                        if (state != null && state.getDestroySpeed(level, pos.offset(ship.circuit.origin())) >= 0)
                            ship.fractures.put(pos.immutable(), state);
                    });
            controller.tick(frame, (local, force) -> {
                if (ShipLayout.withinEditBounds(BlockPos.containing(local)) && Double.isFinite(force.lengthSqr()))
                    ship.hull.impulse(ship.hull.toWorld(physics(local)), physics(force).mul(ForceSink.STEP_SECONDS));
            });
        }
    }

    private static final List<LunarBlockMass> MASS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static double baseBlockMass(BlockState state) {
        return ShipLayout.mass(state);
    }

    public static void registerBlockMass(LunarBlockMass source) {
        MASS.add(Objects.requireNonNull(source));
    }

    static long massRevision(ShipyardCircuit circuit) {
        if (circuit == null || MASS.isEmpty()) return 0;
        long revision = 0;
        var bounds = circuit.backingBounds();
        for (var source : MASS) revision = 31 * revision + source.revision(circuit.level(), bounds);
        return revision;
    }

    static double addedMass(ServerLevel level, BlockPos stored) {
        double mass = 0;
        for (var source : MASS) {
            double extra = source.addedMass(level, stored);
            if (Double.isFinite(extra) && extra > 0) mass += extra;
        }
        return mass;
    }

    static Double overrideMass(ServerLevel level, BlockPos stored) {
        for (var source : MASS) {
            Double override = source.overrideMass(level, stored);
            if (override != null) return override;
        }
        return null;
    }

    /** Revision that changes whenever blocks or block entity data in a backing area change. */
    public static long backingContentRevision(ServerLevel level, BlockPos backingBlock) {
        requireServerThread(level);
        return ShipyardCircuit.contentRevisionAt(level, backingBlock);
    }

    private LunarShipService() {}

    public static BoundingBox localBuildBounds() {
        return BoundingBox.fromCorners(ShipLayout.BUILD_MIN, ShipLayout.BUILD_MAX);
    }

    public static UUID create(ServerLevel level, ShipTransform transform, Map<BlockPos, BlockState> source) {
        return create(level, UUID.randomUUID(), transform, source);
    }

    public static UUID create(ServerLevel level, UUID id, ShipTransform transform, Map<BlockPos, BlockState> source) {
        requireServerThread(level);
        Objects.requireNonNull(id);
        if (level.dimension().equals(ShipyardCircuit.DIMENSION)) {
            throw new IllegalArgumentException("Create ships in a play dimension");
        }
        if (source.isEmpty() || source.size() > ShipLayout.MAX_STATES) {
            throw new IllegalArgumentException("Invalid hull block count");
        }
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        source.forEach((pos, state) -> {
            if (!ShipLayout.withinEditBounds(pos)) throw new IllegalArgumentException("Hull block outside local bounds: " + pos);
            if (!state.isAir()) blocks.put(pos.immutable(), state);
        });

        if (blocks.isEmpty()) throw new IllegalArgumentException("A ship needs at least one hull block");
        Vec3 origin = transform.origin();
        var pose = new Ship.Pose(origin.x, origin.y, origin.z, new LunarPhysics.Rotation(transform.qw(),
            new LunarPhysics.Vec(transform.qx(), transform.qy(), transform.qz())));
        var bounds = pose.worldBounds(ShipLayout.of(blocks).bounds());
        if (!level.isInWorldBounds(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ))
            || !level.isInWorldBounds(BlockPos.containing(
                Math.nextDown(bounds.maxX), Math.nextDown(bounds.maxY), Math.nextDown(bounds.maxZ)))) {
            throw new IllegalArgumentException("Hull outside the world's coordinate limits");
        }

        var save = LunarShipData.get(level);
        if (save.contains(id)) throw new IllegalArgumentException("Duplicate Lunar ship identity " + id);
        ShipyardCircuit circuit = ShipyardCircuit.reserveSameWorld(level, true, id);
        ServerShip ship;
        try {
            circuit.initializeHull(blocks);
            ship = new ServerShip(pose, circuit, true, save);
        } catch (RuntimeException failure) {
            try {
                circuit.close();
            } catch (RuntimeException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }

        ShipServer.addNewShip(level, ship);
        return circuit.identity();
    }

    /** Captures the first hull on a world-space ray, including block entity data. */
    public static Optional<ShipCapture> capture(ServerLevel level, Vec3 start, Vec3 end) {
        requireServerThread(level);
        ShipServer.commit(level);
        var hit = LunarHullQueries.clipHulls(level, start, end, Set.of());
        if (hit.isEmpty()) return Optional.empty();
        var ship = resolve(level, hit.get().ship());
        if (ship == null) return Optional.empty();
        var registry = level.registryAccess();
        var tiles = new LinkedHashMap<BlockPos, ShipCapture.Tile>();
        for (var entry : ship.layout.blocks().entrySet()) {
            if (!entry.getValue().hasBlockEntity()) continue;
            var entity = level.getBlockEntity(ship.circuit.toBacking(entry.getKey()));
            if (entity == null) continue;
            var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
            if (type == null) continue;
            tiles.put(entry.getKey(), new ShipCapture.Tile(type.toString(), entity.saveWithoutMetadata(registry)));
        }
        return Optional.of(new ShipCapture(ship.layout.blocks(), tiles, ship.circuit.origin()));
    }

    /**
     * Creates a stationary ship from a capture, restoring block entity data.
     * The transform origin receives hull-local (0,0,0), as with {@link #create}.
     */
    public static UUID paste(ServerLevel level, ShipCapture capture, ShipTransform transform) {
        requireServerThread(level);
        Objects.requireNonNull(capture);
        Objects.requireNonNull(transform);
        if (level.dimension().equals(ShipyardCircuit.DIMENSION)) {
            throw new IllegalArgumentException("Create ships in a play dimension");
        }
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        capture.blocks().forEach((pos, state) -> {
            if (!ShipLayout.withinEditBounds(pos)) throw new IllegalArgumentException("Hull block outside local bounds: " + pos);
            if (!state.isAir()) blocks.put(pos.immutable(), state);
        });
        if (blocks.isEmpty() || blocks.size() > ShipLayout.MAX_STATES) {
            throw new IllegalArgumentException("Invalid hull block count");
        }
        var pose = poseOf(transform);
        var bounds = pose.worldBounds(ShipLayout.of(blocks).bounds());
        if (!level.isInWorldBounds(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ))
            || !level.isInWorldBounds(BlockPos.containing(
                Math.nextDown(bounds.maxX), Math.nextDown(bounds.maxY), Math.nextDown(bounds.maxZ)))) {
            throw new IllegalArgumentException("Hull outside the world's coordinate limits");
        }
        var save = LunarShipData.get(level);
        UUID id = UUID.randomUUID();
        ShipyardCircuit circuit = ShipyardCircuit.reserveSameWorld(level, true, id);
        ServerShip ship;
        try {
            circuit.initializeHull(blocks);
            restoreTiles(level, circuit, capture, blocks);
            ship = new ServerShip(pose, circuit, true, save);
        } catch (RuntimeException failure) {
            try {
                circuit.close();
            } catch (RuntimeException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
        ShipServer.addNewShip(level, ship);
        return id;
    }

    /** Terrain, entity and hull clearance for a pasted capture, before any blocks are written. */
    public static boolean pasteBlocked(ServerLevel level, ShipCapture capture, ShipTransform transform) {
        requireServerThread(level);
        ShipServer.commit(level);
        var pose = poseOf(transform);
        for (var entry : capture.blocks().entrySet()) {
            BlockPos local = entry.getKey();
            var state = entry.getValue();
            if (state.isAir()) continue;
            var context = BlockPos.containing(pose.toWorld(local.getX() + .5, local.getY() + .5, local.getZ() + .5));
            var collision = state.getCollisionShape(level, context);
            var geometry = collision.isEmpty() ? state.getShape(level, context) : collision;
            for (var box : geometry.toAabbs()) {
                var placed = box.move(local);
                if (ShipPlacementCollision.worldBlocked(level, pose, placed, !collision.isEmpty())) return true;
                for (var ship : ShipServer.ships(level)) {
                    if (ship.save == null) continue;
                    if (ShipPlacementCollision.hullBlocked(new Ship.State(ship.pose, ship.layout), pose, placed)) return true;
                }
            }
        }
        return false;
    }

    private static Ship.Pose poseOf(ShipTransform transform) {
        Vec3 origin = transform.origin();
        return new Ship.Pose(origin.x, origin.y, origin.z, new LunarPhysics.Rotation(transform.qw(),
            new LunarPhysics.Vec(transform.qx(), transform.qy(), transform.qz())));
    }

    private static void restoreTiles(ServerLevel level, ShipyardCircuit circuit, ShipCapture capture,
                                     Map<BlockPos, BlockState> blocks) {
        var registry = level.registryAccess();
        for (var entry : capture.tiles().entrySet()) {
            BlockPos local = entry.getKey();
            if (!blocks.containsKey(local)) continue;
            var tile = entry.getValue();
            var entity = level.getBlockEntity(circuit.toBacking(local));
            if (entity == null) continue;
            var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
            if (type == null || !type.toString().equals(tile.type())) continue;
            CompoundTag stored = tile.tag().copy();
            // Rebase embedded absolute positions that point into the source backing area,
            // the same special case the fracture transfer applies.
            if (ResourceLocation.fromNamespaceAndPath("mekanism", "bounding_block").equals(type)) {
                NbtUtils.readBlockPos(stored, "main").ifPresent(main -> {
                    BlockPos mainLocal = main.subtract(capture.sourceOrigin());
                    if (blocks.containsKey(mainLocal)) {
                        stored.put("main", NbtUtils.writeBlockPos(mainLocal.offset(circuit.origin())));
                    }
                });
            }
            entity.loadWithComponents(stored, registry);
            entity.setChanged();
        }
    }

    public static boolean exists(ServerLevel level, UUID id) {
        requireServerThread(level);
        return LunarShipData.get(level).contains(id);
    }

    public static Optional<ShipSnapshot> find(ServerLevel level, UUID id) {
        requireServerThread(level);
        ShipServer.commit(level);
        return Optional.ofNullable(resolve(level, id)).map(LunarShipService::snapshot);
    }

    public static List<ShipSnapshot> list(ServerLevel level) {
        requireServerThread(level);
        ShipServer.commit(level);
        return ShipServer.ships(level).stream().filter(ship -> ship.save != null)
            .map(LunarShipService::snapshot).toList();
    }

    /** Last committed world centers, including suspended hulls. Does not load chunks or copy blocks. */
    public static Map<UUID, Vec3> hullCenters(ServerLevel level) {
        requireServerThread(level);
        Map<UUID, Vec3> centers = new HashMap<>();
        for (var ship : ShipServer.ships(level)) {
            if (ship.save != null) centers.put(ship.circuit.identity(), ship.pose.worldBounds(ship.layout.bounds()).getCenter());
        }
        for (var saved : LunarShipData.get(level).ships()) {
            if (!centers.containsKey(saved.identity())) centers.put(saved.identity(), saved.worldBounds().getCenter());
        }
        return centers;
    }

    public static Optional<UUID> shipAtBacking(ServerLevel level, BlockPos position) {
        return Optional.ofNullable(ShipyardCircuit.identityAt(level, position));
    }

    public static Optional<Vec3> projectBacking(Level level, Vec3 position) {
        return Optional.ofNullable(ShipMotion.projectBacking(level, position));
    }

    public static Optional<Vec3> toBacking(ServerLevel level, BlockPos reference, Vec3 worldPosition) {
        var circuit = ShipyardCircuit.sameWorldAt(level, reference);
        if (circuit == null) return Optional.empty();
        var local = ShipServer.toLocal(circuit, level, worldPosition);
        return local == null ? Optional.empty() : Optional.of(circuit.toBacking(local));
    }

    /** Check a single added cell against normal ship edit bounds and world collisions. */
    public static boolean canExtend(ServerLevel level, UUID id, BlockPos stored, BlockState state) {
        requireServerThread(level);
        var ship = resolve(level,id);
        return ship != null && !ship.unloading && level.hasChunkAt(stored) && level.getBlockState(stored).isAir()
                && ship.circuit.canPlaceAt(level,ship.pose,stored.subtract(ship.circuit.origin()),state);
    }

    public static Optional<BlockPos> backingBlock(ServerLevel level, UUID id, BlockPos local) {
        requireServerThread(level);
        var ship = resolve(level, id);
        if (ship == null || !ship.circuit.containsLocal(local)) return Optional.empty();
        return Optional.of(ship.circuit.toBacking(local));
    }

    public static Optional<BoundingBox> backingBounds(ServerLevel level, UUID id) {
        requireServerThread(level);
        var ship = resolve(level, id);
        if (ship == null) return Optional.empty();
        var bounds = ship.layout.bounds();
        return Optional.of(BoundingBox.fromCorners(
            ship.circuit.toBacking(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ)),
            ship.circuit.toBacking(BlockPos.containing(
                Math.nextDown(bounds.maxX), Math.nextDown(bounds.maxY), Math.nextDown(bounds.maxZ)))));
    }

    public static boolean isBackingChunk(ServerLevel level, int chunkX, int chunkZ) {
        return ShipyardCircuit.reservesChunk(level, chunkX, chunkZ);
    }

    public static Optional<AABB> findOverlappingHull(ServerLevel level, AABB region) {
        requireServerThread(level);
        return LunarHullQueries.findOverlappingHull(level, region);
    }

    public static boolean remove(ServerLevel level, UUID id) {
        requireServerThread(level);
        var running = resolve(level, id);
        if (running != null) {
            ShipServer.removeShip(level, running);
            return true;
        }
        var data = LunarShipData.get(level);
        var saved = data.ship(id);
        if (saved == null) return false;
        ShipResidency.of(level).cancelIfLoading(id);
        var circuit = ShipyardCircuit.beginRestore(level, id, saved.slot());
        try {
            circuit.loadForRemoval();
            circuit.close();
            data.setShip(saved.slot(), null);
            return true;
        } catch (RuntimeException failure) {
            circuit.detach();
            throw failure;
        }
    }

    public static Optional<com.ruskserver.lunar.api.LunarShips.RigidState> rigidState(ServerLevel level, UUID id) {
        requireServerThread(level);
        ShipServer.commit(level);
        var ship = resolve(level, id);
        if (ship == null) return Optional.empty();
        return Optional.of(new com.ruskserver.lunar.api.LunarShips.RigidState(transform(ship), ship.circuit.origin(),
            minecraft(ship.motion.center()), minecraft(ship.motion.velocity()), minecraft(ship.motion.angularVelocity()),
            ship.motion.mass()));
    }

    public static Optional<com.ruskserver.lunar.api.LunarShips.HullHit> clipHulls(
            ServerLevel level, Vec3 start, Vec3 end, Set<UUID> ignored) {
        requireServerThread(level);
        return LunarHullQueries.clipHulls(level, start, end, ignored);
    }

    public static boolean hasHullAbove(ServerLevel level, Vec3 position, UUID ignored) {
        requireServerThread(level);
        return LunarHullQueries.hasHullAbove(level, position, ignored);
    }

    public static void settleForTransfer(ServerLevel level) {
        requireServerThread(level);
        for (var body : ShipServer.ships(level)) body.awaitPhysics();
        ShipServer.commit(level);
    }

    public static Map<UUID,AABB> persistentBounds(ServerLevel level) {
        requireServerThread(level);
        var result = new HashMap<UUID,AABB>();
        for (var saved : LunarShipData.get(level).ships()) result.put(saved.identity(),saved.worldBounds());
        return Map.copyOf(result);
    }

    public static boolean translateGroup(ServerLevel level, Set<UUID> ids, BlockPos offset) {
        requireServerThread(level);
        if (ids.isEmpty()) return true;
        var data = LunarShipData.get(level);
        for (var joint : data.joints())
            if (ids.contains(joint.first().ship()) != ids.contains(joint.second().ship())) return false;
        var live = new java.util.ArrayList<ServerShip>();
        for (UUID id : ids) {
            if (!data.contains(id)) return false;
            var body = resolve(level,id);
            if (body != null) {
                if (body.unloading) return false;
                live.add(body);
                body.awaitPhysics();
            }
        }
        ShipServer.commit(level);
        var delta = Vec3.atLowerCornerOf(offset);
        for (UUID id : ids) {
            var saved = data.ship(id);
            if (saved == null || !level.getWorldBorder().isWithinBounds(BlockPos.containing(saved.worldBounds().getCenter().add(delta))))
                return false;
        }
        for (UUID id : ids) {
            ShipResidency.of(level).cancelIfLoading(id);
            var body = resolve(level,id);
            if (body != null) {
                body.translateInstantly(offset);
            } else {
                var saved = data.ship(id);
                var p = saved.pose();
                var pose = new Ship.Pose(p.x()+delta.x,p.y()+delta.y,p.z()+delta.z,p.rotation());
                data.setShip(saved.slot(), new LunarShipData.SavedShip(saved.slot(),id,pose,saved.velocity(),
                        saved.angularVelocity(),saved.worldPhysics(),saved.worldBounds().move(delta)));
            }
        }
        ShipServer.publish(level,live);
        return true;
    }

    public static boolean liftConnected(ServerLevel level, UUID id, double dy) {
        requireServerThread(level);
        ShipServer.commit(level);
        var connected = connectedShips(level, id);
        if (connected.isEmpty() || !Double.isFinite(dy) || dy <= 0) return false;
        var ships = connected.stream().map(shipId -> resolve(level, shipId)).toList();
        if (ships.stream().anyMatch(Objects::isNull)) return false;
        ships.forEach(ServerShip::awaitPhysics);
        ShipServer.commit(level);
        for (var ship : ships) {
            if (ship.pose.worldBounds(ship.layout.bounds()).maxY + dy >= level.getMaxBuildHeight())
                return false;
        }
        for (var ship : ships) ship.stageVerticalRecovery(dy);
        ShipServer.commit(level);
        return true;
    }

    public static void setHorizontalLimit(ServerLevel level, double radius) {
        requireServerThread(level);
        if (!Double.isFinite(radius) || radius < 0) throw new IllegalArgumentException("Invalid radius");
        if (radius == 0) ShipServer.HORIZONTAL_LIMITS.remove(level);
        else ShipServer.HORIZONTAL_LIMITS.put(level, radius);
    }

    public static boolean setMotion(ServerLevel level, UUID id, Vec3 velocity, Vec3 angularVelocity) {
        requireServerThread(level);
        ShipServer.commit(level);
        var ship = resolve(level, id);
        if (ship == null) return false;
        ship.awaitPhysics();
        ShipServer.commit(level);
        ship.hull.restoreMotion(physics(velocity), physics(angularVelocity));
        ship.motion = ship.readMotion();
        ship.checkpoint();
        return true;
    }

    public static boolean applyImpulse(ServerLevel level, UUID id, Vec3 localPoint, Vec3 worldImpulse) {
        requireServerThread(level);
        if (!ShipLayout.withinEditBounds(BlockPos.containing(localPoint)) || !Double.isFinite(worldImpulse.lengthSqr())) {
            throw new IllegalArgumentException("Invalid ship impulse or application point");
        }
        ShipServer.commit(level);
        var ship = resolve(level, id);
        if (ship == null) return false;
        ship.awaitPhysics();
        ShipServer.commit(level);
        ship.hull.impulse(ship.hull.toWorld(physics(localPoint)), physics(worldImpulse));
        ship.motion = ship.readMotion();
        return true;
    }

    public static UUID attachHinge(ServerLevel level, UUID firstShip, UUID secondShip, Vec3 pivot, Vec3 axis) {
        requireServerThread(level);
        ShipServer.commit(level);
        var first = resolve(level, firstShip);
        var second = resolve(level, secondShip);
        if (first == null || second == null || first == second) {
            throw new IllegalArgumentException("Choose two different loaded ships in this dimension");
        }
        if (first.pose.worldBounds(first.layout.bounds()).distanceToSqr(pivot) > 4
            || second.pose.worldBounds(second.layout.bounds()).distanceToSqr(pivot) > 4) {
            throw new IllegalArgumentException("Place the pivot within two blocks of both hulls");
        }
        double scale = Math.max(Math.abs(axis.x), Math.max(Math.abs(axis.y), Math.abs(axis.z)));
        if (scale == 0 || !Double.isFinite(scale)) throw new IllegalArgumentException("Invalid hinge axis");
        var scaled = new LunarPhysics.Vec(axis.x / scale, axis.y / scale, axis.z / scale);
        var direction = scaled.mul(1 / scaled.length());
        for (Joint joint : first.save.joints()) {
            if (joint.connects(firstShip) && joint.connects(secondShip)) {
                throw new IllegalArgumentException("These ships already share a hinge");
            }
        }
        UUID id = UUID.randomUUID();
        first.save.addJoint(new Joint(id, endpoint(first, pivot, direction), endpoint(second, pivot, direction)));
        return id;
    }

    public static Set<UUID> connectedShips(ServerLevel level, UUID id) {
        requireServerThread(level);
        var ship = resolve(level, id);
        if (ship == null) return Set.of();
        if (!ship.save.hasJoints()) return Set.of(id);
        var loaded = new HashSet<UUID>();
        for (var other : ShipServer.ships(level)) {
            if (other.save != null) loaded.add(other.circuit.identity());
        }
        var edges = new HashMap<UUID, List<UUID>>();
        for (Joint joint : ship.save.joints()) {
            UUID first = joint.first().ship();
            UUID second = joint.second().ship();
            if (!loaded.contains(first) || !loaded.contains(second)) continue;
            edges.computeIfAbsent(first, unused -> new ArrayList<>()).add(second);
            edges.computeIfAbsent(second, unused -> new ArrayList<>()).add(first);
        }
        var seen = new HashSet<UUID>();
        var pending = new ArrayDeque<UUID>();
        seen.add(id);
        pending.add(id);
        while (!pending.isEmpty()) {
            for (UUID neighbor : edges.getOrDefault(pending.removeFirst(), List.of())) {
                if (seen.add(neighbor)) pending.add(neighbor);
            }
        }
        return Set.copyOf(seen);
    }

    public static List<ShipHinge> listHinges(ServerLevel level) {
        requireServerThread(level);
        return StreamSupport.stream(LunarShipData.get(level).joints().spliterator(), false)
            .map(joint -> new ShipHinge(joint.id(), joint.first().ship(), minecraft(joint.first().anchor()),
                minecraft(joint.first().axis()), joint.second().ship(), minecraft(joint.second().anchor()),
                minecraft(joint.second().axis())))
            .toList();
    }

    public static boolean removeHinge(ServerLevel level, UUID id) {
        requireServerThread(level);
        return LunarShipData.get(level).removeJoint(Objects.requireNonNull(id));
    }

    private static void requireServerThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Lunar API requires the logical server thread");
    }

    private static ServerShip resolve(ServerLevel level, UUID id) {
        Objects.requireNonNull(id);
        for (ServerShip ship : ShipServer.ships(level)) {
            if (ship.save != null && ship.circuit.identity().equals(id)) return ship;
        }
        return null;
    }

    private static ShipTransform transform(ServerShip ship) {
        var pose = ship.pose;
        var q = pose.rotation();
        return new ShipTransform(new Vec3(pose.x(), pose.y(), pose.z()), q.v().x(), q.v().y(), q.v().z(), q.w());
    }

    private static ShipSnapshot snapshot(ServerShip ship) {
        return new ShipSnapshot(ship.circuit.identity(), transform(ship), ship.pose.worldBounds(ship.layout.bounds()),
            minecraft(ship.motion.velocity()), minecraft(ship.motion.angularVelocity()), ship.layout.blocks());
    }

    private static Endpoint endpoint(ServerShip ship, Vec3 pivot, LunarPhysics.Vec axis) {
        return new Endpoint(ship.circuit.identity(), physics(ship.pose.toLocal(pivot)), ship.pose.rotation().inverse(axis));
    }

    private static Vec3 minecraft(LunarPhysics.Vec vec) {
        return new Vec3(vec.x(), vec.y(), vec.z());
    }

    private static LunarPhysics.Vec physics(Vec3 vec) {
        return new LunarPhysics.Vec(vec.x, vec.y, vec.z);
    }
}
