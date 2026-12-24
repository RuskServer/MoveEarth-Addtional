package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.LunarMod;
import com.ruskserver.lunar.network.ShipPackets;
import com.ruskserver.lunar.physics.LunarPhysics;
import com.ruskserver.lunar.physics.TerrainSections;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import com.ruskserver.lunar.ship.ServerShip.Hold;
import com.ruskserver.lunar.ship.ServerShip.Input;
import com.ruskserver.lunar.ship.ServerShip.Mining;
import com.ruskserver.lunar.ship.ServerShip.Thrust;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.BundlerInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = LunarMod.ID)
public final class ShipServer {
    static final Map<ServerLevel, Double> HORIZONTAL_LIMITS = new IdentityHashMap<>();
    private static final Map<ServerLevel, List<ServerShip>> SHIPS = new IdentityHashMap<>();
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private static ExecutorService workers;

    static List<ServerShip> ships(ServerLevel level) {
        return SHIPS.getOrDefault(level, List.of());
    }

    static ServerShip find(ServerLevel level, int generation) {
        return ships(level).stream().filter(ship -> ship.generation == generation).findFirst().orElse(null);
    }

    private static ServerShip find(ServerLevel level, ShipyardCircuit circuit) {
        return ships(level).stream().filter(ship -> ship.circuit == circuit).findFirst().orElse(null);
    }

    static ServerShip nearest(ServerLevel level, Vec3 point) {
        ServerShip nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (ServerShip ship : ships(level)) {
            double delta = ship.pose.worldBounds(ship.layout.bounds()).distanceToSqr(point);
            if (delta < distance) {
                distance = delta;
                nearest = ship;
            }
        }
        return nearest;
    }

    private static void add(ServerLevel level, ServerShip ship) {
        ship.lastNearbyTick = level.getGameTime();
        SHIPS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(ship);
    }

    static void addNewShip(ServerLevel level, ServerShip ship) {
        add(level, ship);
        ship.checkpoint();
        publish(level, ship);
    }

    static void addRestoredShips(ServerLevel level, List<ServerShip> ships) {
        for (var ship : ships) {
            add(level, ship);
            ship.checkpoint();
        }
        publish(level, ships);
    }

    static void suspend(ServerLevel level, List<ServerShip> component) {
        for (var ship : component) {
            if (!ships(level).remove(ship)) continue;
            ship.checkpoint();
            if(ship.save!=null) ship.save.distant.remember(ship.save,ship);
            ship.circuit.detach();
            forget(level, ship);
        }
    }

    static Ship.State state(ServerLevel level, Vec3 position) {
        ServerShip ship = nearest(level, position);
        return ship == null ? null : new Ship.State(ship.pose, ship.layout);
    }

    static List<Ship.State> collisionStates(ServerLevel level, AABB path) {
        var result = new ArrayList<Ship.State>();
        for (ServerShip ship : ships(level)) {
            if (ship.pose.worldBounds(ship.layout.bounds().inflate(2)).intersects(path)) {
                result.add(new Ship.State(ship.pose, ship.layout));
            }
        }
        return result;
    }

    static Ship.State storageState(ServerLevel level, BlockPos stored) {
        var circuit = ShipyardCircuit.sameWorldAt(level, stored);
        if (circuit == null) return null;
        ServerShip ship = find(level, circuit);
        return ship == null ? null : new Ship.State(ship.pose, ship.layout);
    }

    static BlockPos fallingDestination(ServerLevel level, FallingBlockEntity entity) {
        ServerShip ship = nearest(level, entity.position());
        if (ship == null) return null;
        ShipyardCircuit circuit = ship.circuit;
        Vec3 local = ship.pose.toLocal(entity.position());
        BlockPos destination = BlockPos.containing(local.add(0, .00001, 0));
        if (!ship.circuit.containsLocal(destination) || !Ship.supported(entity, new Ship.State(ship.pose, ship.layout))) return null;
        return circuit.toBacking(destination);
    }

    static void projectSpawn(ShipyardCircuit circuit, ServerLevel level, Entity entity) {
        ServerShip ship = find(level, circuit);
        if (ship == null) return;
        Vec3 local = circuit.fromBacking(entity.position());
        Vec3 now = ship.pose.toWorld(local.x, local.y, local.z);
        Vec3 before = ship.previousPose.toWorld(local.x, local.y, local.z);
        float yaw = entity.getYRot();
        ShipInteraction.projectEntity(entity, ship.pose, now, now.subtract(before));
        if (entity instanceof Boat && ShipInteraction.hasItemTarget()) {
            entity.setYRot(yaw);
            entity.yRotO = yaw;
        }
    }

    static BlockPos blastCell(ServerLevel level, double x, double y, double z, BlockPos worldCell) {
        for (ServerShip ship : ships(level)) {
            Vec3 local = ship.pose.toLocal(new Vec3(x, y, z));
            if (!ship.layout.bounds().contains(local)) continue;
            BlockPos cell = BlockPos.containing(local);
            if (!ship.circuit.state(cell).isAir()) return ship.circuit.toBacking(cell);
        }
        return worldCell;
    }

    static AABB projectBox(ShipyardCircuit circuit, ServerLevel level, AABB local) {
        ServerShip ship = find(level, circuit);
        return ship == null ? null : ship.pose.worldBounds(local);
    }

    static float projectYaw(ShipyardCircuit circuit, ServerLevel level, float yaw) {
        ServerShip ship = find(level, circuit);
        return ship == null ? yaw : yaw - (float) Math.toDegrees(ship.pose.yaw());
    }

    static Vec3 projectPoint(ShipyardCircuit circuit, ServerLevel level, Vec3 local) {
        ServerShip ship = find(level, circuit);
        return ship == null ? null : ship.pose.toWorld(local.x, local.y, local.z);
    }

    static <T extends Entity> List<T> visibleEntities(ShipyardCircuit circuit, ServerLevel level,
                                                       Class<T> type, AABB local, Predicate<? super T> filter) {
        ServerShip ship = find(level, circuit);
        if (ship == null) return List.of();
        return level.getEntitiesOfClass(type, ship.pose.worldBounds(local), entity -> {
            if (!filter.test(entity)) return false;
            Vec3 center = ship.pose.toLocal(entity.getBoundingBox().getCenter());
            double radius = entity.getBbWidth() * .5
                * (Math.abs(Math.cos(ship.pose.yaw())) + Math.abs(Math.sin(ship.pose.yaw())));
            AABB box = new AABB(center.x - radius, center.y - entity.getBbHeight() * .5, center.z - radius,
                center.x + radius, center.y + entity.getBbHeight() * .5, center.z + radius);
            return local.intersects(box);
        });
    }

    @SubscribeEvent
    public static void stepOnShip(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || entity.isSpectator() || !entity.isAlive()) return;
        if (ships(level).isEmpty()) return;
        if (entity instanceof FallingBlockEntity || entity instanceof AbstractMinecart) {
            var previous = ShipyardCircuit.sameWorldAt(level, BlockPos.containing(entity.xo, entity.yo, entity.zo));
            if (previous != null && ShipyardCircuit.sameWorldAt(level, entity.blockPosition()) != previous) {
                projectSpawn(previous, level, entity);
                entity.setOldPosAndRot();
            }
        }
        ServerShip ship = nearest(level, entity.position());
        if (ship == null) return;
        Vec3 feet = ship.pose.toLocal(entity.position());
        if (!ship.layout.bounds().inflate(.5).contains(feet)) return;

        double width = entity.getBbWidth() * .5;
        BlockPos from = BlockPos.containing(feet.add(-width, -.25, -width));
        BlockPos to = BlockPos.containing(feet.add(width, .125, width));
        for (BlockPos local : BlockPos.betweenClosed(from, to)) {
            var state = ship.circuit.state(local);
            if (state.getBlock() instanceof BasePressurePlateBlock) {
                state.entityInside(level, ship.circuit.toBacking(local), entity);
            }
        }
    }

    static Vec3 toLocal(ShipyardCircuit circuit, ServerLevel level, Vec3 world) {
        ServerShip ship = find(level, circuit);
        return ship == null ? null : ship.pose.toLocal(world);
    }

    static boolean canReachBacking(ServerPlayer player, ShipyardCircuit circuit, BlockPos local, double padding) {
        Vec3 eye = toLocal(circuit, player.serverLevel(), player.getEyePosition());
        return player.isAlive() && eye != null && ShipMotion.withinBlockReach(player, eye, local, padding);
    }

    static boolean canUseContainer(net.minecraft.world.entity.player.Player player, ServerLevel level,
                                   ShipyardCircuit circuit, BlockPos local) {
        ServerShip ship = find(level, circuit);
        if (ship == null) return false;
        Ship.Pose pose = ship.pose;
        Vec3 point = pose.toWorld(local.getX() + .5, local.getY() + .5, local.getZ() + .5);
        double reach = player.blockInteractionRange() + 1;
        return player.getEyePosition().distanceToSqr(point) <= reach * reach;
    }

    public static void grip(ServerPlayer player, int generation) {
        ServerLevel level = player.serverLevel();
        ServerShip ship = find(level, generation);
        if (ship == null || !validOperator(player, level)) return;
        if (ship.hold != null) {
            if (ship.hold.player() != player) return;
            ship.hold = null;
            ship.brake = true;
            PacketDistributor.sendToPlayer(player, new ShipPackets.Held(ship.generation, false));
            player.displayClientMessage(Component.translatableWithFallback("lunar.gun.released", "Ship released"), true);
            return;
        }
        var hit = ship.layout.target(player, ship.pose, 1, ShipGun.MAX_DISTANCE);
        if (hit == null) {
            player.displayClientMessage(Component.translatableWithFallback("lunar.gun.out_of_reach", "Aim at a ship block within reach"), true);
            return;
        }
        Vec3 anchor = hit.getLocation();
        double distance = player.getEyePosition().distanceTo(ship.pose.toWorld(anchor.x, anchor.y, anchor.z));
        ship.hold = new Hold(player, hit.getBlockPos(), anchor, Math.clamp(distance, ShipGun.MIN_DISTANCE, ShipGun.MAX_DISTANCE));
        PacketDistributor.sendToPlayer(player, new ShipPackets.Held(ship.generation, true));
        showDistance(player, ship.hold.distance());
    }

    public static void scroll(ServerPlayer player, ShipPackets.Scroll request) {
        ServerLevel level = player.serverLevel();
        ServerShip ship = find(level, request.generation());
        if (ship == null || !validOperator(player, level)) return;
        Hold hold = ship.hold;
        if (hold == null || hold.player() != player) return;
        double distance = Math.clamp(hold.distance() + Math.clamp(request.steps(), -4, 4) * ShipGun.SCROLL_STEP,
            ShipGun.MIN_DISTANCE, ShipGun.MAX_DISTANCE);
        ship.hold = new Hold(player, hold.cell(), hold.anchor(), distance);
        showDistance(player, distance);
    }

    private static void showDistance(ServerPlayer player, double distance) {
        player.displayClientMessage(Component.translatableWithFallback("lunar.gun.grabbed", "Ship grabbed (%s blocks)",
            String.format(Locale.ROOT, "%.1f", distance)), true);
    }

    private static boolean validOperator(ServerPlayer player, ServerLevel level) {
        return player.serverLevel() == level && player.isAlive() && !player.isRemoved()
            && player.isCreative() && ShipGun.isGun(player.getMainHandItem());
    }

    private static void driveGun(ServerLevel level, ServerShip ship) {
        Hold hold = ship.hold;
        if (hold != null && validOperator(hold.player(), level)) {
            var anchor = ship.hull.toWorld(new LunarPhysics.Vec(hold.anchor().x, hold.anchor().y, hold.anchor().z));
            Vec3 eye = hold.player().getEyePosition();
            if (eye.distanceToSqr(new Vec3(anchor.x(), anchor.y(), anchor.z())) <= Math.pow(ShipGun.MAX_DISTANCE + 8, 2)) {
                Vec3 target = eye.add(hold.player().getViewVector(1).scale(hold.distance()));
                var speed = new LunarPhysics.Vec(target.x - anchor.x(), target.y - anchor.y(), target.z - anchor.z()).mul(8);
                if (speed.length() > ShipGun.MAX_SPEED) speed = speed.mul(ShipGun.MAX_SPEED / speed.length());
                ship.hull.setGripped(true);
                ship.hull.setVelocity(speed.length() < .04 ? LunarPhysics.Vec.ZERO : speed);
                ship.brake = false;
                return;
            }
        }
        ship.hull.setGripped(false);
        if (hold != null || ship.brake) {
            if (hold != null && hold.player().serverLevel() == level && !hold.player().isRemoved()) {
                PacketDistributor.sendToPlayer(hold.player(), new ShipPackets.Held(ship.generation, false));
            }
            ship.hull.setVelocity(LunarPhysics.Vec.ZERO);
            ship.hull.stopSpin();
            ship.hold = null;
            ship.brake = false;
        }
    }

    static void removeShip(ServerLevel level, ServerShip ship) {
        commit(level);
        ship.destroy();
        ships(level).remove(ship);
        forget(level, ship);
    }

    private static ShipPackets.Frame hiddenFrame(ServerLevel level, ServerShip ship, long tick) {
        return new ShipPackets.Frame(level.dimension().location(), ship.generation, ship.circuit.slot(),
            tick, false, false, null, null, ShipPackets.Effects.EMPTY, Map.of());
    }

    private static void forget(ServerLevel level, ServerShip ship) {
        var frame = hiddenFrame(level, ship, ship.frame + 1);
        for (ServerPlayer player : level.players()) {
            if (ship.sentLayouts.containsKey(player) && player.connection.hasChannel(ShipPackets.Frame.TYPE))
                PacketDistributor.sendToPlayer(player, frame);
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ShipyardCircuit.keepActive(level);
        if (!level.tickRateManager().runsNormally()) return;
        commit(level);
        for (ServerShip ship : List.copyOf(ships(level))) {
            if (ship.job() == null && !ship.fractures.isEmpty()) applyFractures(level, ship);
        }
        var data = LunarShipData.get(level);
        if (!level.dimension().equals(ShipyardCircuit.DIMENSION)) ShipResidency.of(level).tick(level, data);
        if (!level.dimension().equals(ShipyardCircuit.DIMENSION)) data.distant.tick(level,data);
        if (ships(level).isEmpty()) return;
        var waitingForJoint = ShipJoints.waitingForPhysics(data, ships(level));
        var inputs = new LinkedHashMap<ServerShip, ServerShip.PhysicsInput>();
        for (ServerShip ship : List.copyOf(ships(level))) {
            if (ship.unloading || ship.job() != null || waitingForJoint.contains(ship)) continue;
            var input = preparePhysics(level, ship);
            if (input != null) inputs.put(ship, input);
        }
        if (inputs.isEmpty()) return;
        if (workers == null) workers = Executors.newFixedThreadPool(2,
            Thread.ofPlatform().daemon().name("ship-physics-", 0).factory());
        ShipJoints.schedule(data, inputs, workers);
    }

    private static void applyFractures(ServerLevel level, ServerShip parent) {
        var circuit = parent.circuit;
        var requests = new LinkedHashMap<>(parent.fractures);
        parent.fractures.clear();
        if (requests.entrySet().stream().noneMatch(e -> circuit.state(e.getKey()) == e.getValue())) return;

        var before = circuit.snapshot().connectedParts();
        boolean removed = false;
        for (var entry : requests.entrySet()) {
            var pos = entry.getKey();
            if (circuit.state(pos) != entry.getValue()) continue;
            circuit.set(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            removed |= circuit.state(pos).isAir();
        }
        if (!removed) return;
        var detached = ShipFracture.detached(before, circuit.snapshot().connectedParts());
        for (var part : detached) {
            ShipyardCircuit target = null;
            ServerShip child;
            try {
                target = ShipyardCircuit.reserveSameWorld(level, true, java.util.UUID.randomUUID());
                circuit.copyPartTo(target, part);
                child = new ServerShip(parent.pose, target, parent.worldPhysics, parent.save);
            } catch (RuntimeException failure) {
                if (target != null) target.close();
                LOGGER.warn("Could not detach fractured section of ship {}", circuit.identity(), failure);
                continue;
            }
            circuit.finishPartTransfer(target, part);
            child.hull.restoreMotion(parent.hull.velocityAt(child.hull.center()), parent.hull.angularVelocity());
            child.motion = child.readMotion();
            addNewShip(level, child);
            var edge = part.iterator().next();
            search: for (var removedCell : requests.keySet()) {
                for (var direction : net.minecraft.core.Direction.values()) {
                    if (part.contains(removedCell.relative(direction))) {
                        edge = removedCell;
                        break search;
                    }
                }
            }
            var rupture = child.pose.toWorld(edge.getX() + .5, edge.getY() + .5, edge.getZ() + .5);
            var speed = child.hull.velocity();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.ruskserver.lunar.api.LunarFractureEvent(
                level, target.origin(), child.generation, rupture, new Vec3(speed.x(), speed.y(), speed.z())));
        }
    }

    private static ServerShip.PhysicsInput preparePhysics(ServerLevel level, ServerShip ship) {
        long start = System.nanoTime();
        if (level.isRaining() && ship.frame % 8 == 0) {
            int maxLayers = Math.min(8, level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_SNOW_ACCUMULATION_HEIGHT));
            if (maxLayers > 0) ship.circuit.applySnow(ship.pose, ship.layout, maxLayers);
        }
        ship.staged = ship.circuit.snapshot();
        for (Input input : ship.queued.values()) ShipBlockEdits.apply(level, ship, input);
        ship.queued.clear();
        ship.staged = ship.circuit.snapshot();
        long massRevision = LunarShipService.massRevision(ship.circuit);
        if (ship.staged != ship.layout || ship.massRevision != massRevision) {
            var cells = ship.staged.physicsBlocks();
            if (!cells.hasCollision()) {
                removeShip(level, ship);
                return null;
            }
            ship.hull.replaceBlocks(cells.cells(), cells.partial());
            ship.massRevision = massRevision;
        }
        if (LunarShipService.moored(level, ship)) return null;
        driveGun(level, ship);
        LunarShipService.driveControllers(level, ship);
        if (ship.thrust != null) {
            Thrust thrust = ship.thrust;
            var rotation = ship.hull.rotation();
            var anchor = ship.hull.center().add(rotation.rotate(new LunarPhysics.Vec(0, 0, thrust.offset())));
            var impulse = rotation.rotate(new LunarPhysics.Vec(thrust.force() * .05, 0, 0));
            ship.hull.impulse(anchor, impulse);
            ship.thrust = thrust.ticks() == 1 ? null : new Thrust(thrust.force(), thrust.offset(), thrust.ticks() - 1);
        }
        if (ship.boost != 0) {
            ship.hull.setHorizontalSpeed(ship.boost);
            ship.boost = 0;
        }
        var bounds = LunarPhysics.sweptBounds(ship.hull, .05);
        BlockPos from = BlockPos.containing(bounds.min().x()-1, bounds.min().y()-1, bounds.min().z()-1);
        BlockPos to = BlockPos.containing(bounds.max().x()+1, bounds.max().y()+1, bounds.max().z()+1);
        var terrain = ship.terrainCapture.query(level, from, to, ship.worldPhysics);
        ship.cacheHits = terrain.hits();
        ship.cacheMisses = terrain.misses();
        ship.captureNs = System.nanoTime() - start;
        var coverage = new LunarPhysics.Bounds(new LunarPhysics.Vec(from.getX(), from.getY(), from.getZ()),
            new LunarPhysics.Vec(to.getX() + 1., to.getY() + 1., to.getZ() + 1.));
        return new ServerShip.PhysicsInput(terrain, coverage);
    }

    @SubscribeEvent
    public static void beforePlayer(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            commit(player.serverLevel());
        }
    }

    @SubscribeEvent
    public static void finish(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            commit(level);
            for (var player : level.players()) ShipWalkServer.track(player);
        }
    }

    static void commit(ServerLevel level) {
        ArrayList<ServerShip> advanced = null;
        ArrayList<Ship.Transit> transits = null;
        // A jointed group shares one future. Commit all of its endpoints together, or defer all to
        // the next checkpoint if the worker is still running. No server tick waits for a solve.
        IdentityHashMap<java.util.concurrent.CompletableFuture<?>, Boolean> readyJobs = null;
        for (ServerShip ship : ships(level)) {
            var job = ship.job();
            if (job == null) continue;
            if (readyJobs == null) readyJobs = new IdentityHashMap<>();
            if (!readyJobs.computeIfAbsent(job, java.util.concurrent.CompletableFuture::isDone)) continue;
            Ship.Transit transit = ship.advance(HORIZONTAL_LIMITS.get(level));
            if (transit == null) continue;
            if (advanced == null) {
                advanced = new ArrayList<>();
                transits = new ArrayList<>();
            }
            transits.add(transit);
            advanced.add(ship);
        }
        if (advanced == null) return;
        for (ServerPlayer player : level.players()) {
            if (player.connection.hasChannel(ShipPackets.Frame.TYPE)) ShipMotion.transport(player, transits);
        }
        var mobile = java.util.Collections.newSetFromMap(new IdentityHashMap<Entity, Boolean>());
        for (var transit : transits) {
            var from = transit.before();
            var to = transit.after();
            if (from.pose().equals(to.pose())) continue;
            AABB area = from.pose().worldBounds(from.layout().bounds())
                .minmax(to.pose().worldBounds(to.layout().bounds())).inflate(.65);
            mobile.addAll(level.getEntities((Entity) null, area, entity ->
                !(entity instanceof ServerPlayer) && ShipMotion.transportable(entity)
                    && (!(entity instanceof Boat boat)
                        || !(boat.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player))));
        }
        for (Entity entity : mobile) ShipMotion.transport(entity, transits);
        for (ServerShip ship : advanced) finishFrame(level, ship);
        publish(level, advanced);
    }

    private static void finishFrame(ServerLevel level, ServerShip ship) {
        ship.sentLayouts.keySet().retainAll(level.players());
        ship.sentTiles.keySet().retainAll(level.players());
        ship.lastEdit.keySet().retainAll(level.players());
        ship.mining.values().removeIf(mining -> level.getGameTime() - mining.tick() > 2);
    }

    @SubscribeEvent
    public static void pauseStoredEntity(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer) && event.getEntity().level() instanceof ServerLevel level
            && ShipyardCircuit.dormantCell(level, event.getEntity().blockPosition())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void joinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level
            && !ShipyardCircuit.acceptStoredEntity(level, event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ShipResidency.close(level);
            HORIZONTAL_LIMITS.remove(level);
            var removed = SHIPS.remove(level);
            if (removed != null) for (ServerShip ship : removed) {
                if (ship.save == null) ship.destroy();
                else ship.circuit.detach();
            }
            TerrainSections.unload(level);
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        for (var level : event.getServer().getAllLevels()) ShipResidency.close(level);
        SHIPS.forEach((level, localShips) -> {
            localShips.forEach(ServerShip::awaitPhysics);
            commit(level);
            localShips.removeIf(ship -> {
                if (ship.save != null) {
                    ship.checkpoint();
                    return false;
                }
                ship.destroy();
                return true;
            });
        });
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SHIPS.values().forEach(ships -> ships.forEach(ship -> ship.circuit.detach()));
        HORIZONTAL_LIMITS.clear();
        SHIPS.clear();
        if (workers != null) {
            workers.shutdown();
            workers = null;
        }
    }

    @SubscribeEvent
    public static void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (ShipyardCircuit.storedCart(event.getEntity().getVehicle())) event.getEntity().stopRiding();
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (ServerShip ship : ships(player.serverLevel())) {
            ship.sentLayouts.remove(player);
            ship.sentTiles.remove(player);
        }
    }

    static void forwardBlockEvent(ShipyardCircuit circuit, ServerLevel level, BlockEventData event) {
        ServerShip ship = find(level, circuit);
        if (ship == null) return;
        var packet = new ShipPackets.BlockEvent(level.dimension().location(), ship.generation,
            circuit.fromBacking(event.pos()), BuiltInRegistries.BLOCK.getId(event.block()), event.paramA(), event.paramB());
        for (ServerPlayer player : level.players()) {
            if (ship.sentLayouts.containsKey(player) && player.connection.hasChannel(ShipPackets.BlockEvent.TYPE))
                PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private record ShipFrames(ServerShip ship, ShipPackets.Frame movement, ShipPackets.Frame snapshot) {
        ShipPackets.Frame forPlayer(ServerPlayer player) {
            boolean layoutChanged = ship.sentLayouts.put(player, ship.layout) != ship.layout;
            boolean tileChanged = ship.sentTiles.put(player, ship.tiles) != ship.tiles;
            return layoutChanged || tileChanged ? snapshot : movement;
        }
    }

    private static void publish(ServerLevel level, ServerShip ship) {
        publish(level, List.of(ship));
    }

    static void publish(ServerLevel level, List<ServerShip> ships) {
        var frames = new IdentityHashMap<ServerShip, ShipFrames>();
        int range = ShipResidency.range(level);
        for (ServerPlayer player : level.players()) {
            if (!player.connection.hasChannel(ShipPackets.Frame.TYPE)) continue;
            var packets = new ArrayList<ShipPackets.Frame>();
            for (var ship : ships) {
                boolean tracked = ship.sentLayouts.containsKey(player);
                if (ShipResidency.nearby(player, ship.pose.worldBounds(ship.layout.bounds()), range, tracked)
                    || player.getVehicle() != null
                        && ship.circuit.identity().equals(ShipyardCircuit.identityAt(level, player.getVehicle().blockPosition()))) {
                    packets.add(frames.computeIfAbsent(ship, body -> frames(level, body)).forPlayer(player));
                } else if (tracked) {
                    ship.sentLayouts.remove(player);
                    ship.sentTiles.remove(player);
                    packets.add(hiddenFrame(level, ship, ship.frame));
                }
            }
            for (int offset = 0; offset < packets.size(); offset += BundlerInfo.BUNDLE_SIZE_LIMIT) {
                int end = Math.min(packets.size(), offset + BundlerInfo.BUNDLE_SIZE_LIMIT);
                PacketDistributor.sendToPlayer(player, packets.get(offset),
                    packets.subList(offset + 1, end).toArray(ShipPackets.Frame[]::new));
            }
        }
    }

    private static ShipFrames frames(ServerLevel level, ServerShip ship) {
        var dimension = level.dimension().location();
        var cracks = new LinkedHashMap<BlockPos, Integer>();
        for (Mining mining : ship.mining.values()) {
            if (cracks.size() >= ShipPackets.MAX_AUXILIARY_ENTRIES) break;
            int stage = mining.operation().crackStage();
            if (stage >= 0 && stage <= 9) cracks.merge(mining.position(), stage, Math::max);
        }
        var effects = new ShipPackets.Effects(cracks, ship.circuit.fallingBlocks(), ship.circuit.carts());
        var updated = ship.circuit.updateTags(ship.layout);
        if (!ship.tiles.equals(updated)) ship.tiles = updated;
        var frame = new ShipPackets.Frame(dimension, ship.generation, ship.circuit.slot(), ship.frame, true, true,
            ship.pose, null, effects, Map.of(), null);
        var snapshot = new ShipPackets.Frame(dimension, ship.generation, ship.circuit.slot(), ship.frame, true, true,
            ship.pose, ship.layout, effects, ship.tiles, null);
        return new ShipFrames(ship, frame, snapshot);
    }
}
