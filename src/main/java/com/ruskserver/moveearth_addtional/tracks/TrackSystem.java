package com.ruskserver.moveearth_addtional.tracks;

import com.ruskserver.moveearth_addtional.tracks.physics.TrackMath;
import com.ruskserver.moveearth_addtional.tracks.geometry.TrackBodyLimit;
import com.ruskserver.moveearth_addtional.tracks.geometry.TrackRowIndex;
import com.ruskserver.moveearth_addtional.tracks.geometry.TrackTopology;
import com.ruskserver.moveearth_addtional.tracks.sync.TrackUpdatePolicy;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TrackSystem {
    private static final Map<Level, State> LEVELS = new IdentityHashMap<>();
    private static final Comparator<Loop> LOOP_ORDER = Comparator.comparing(loop -> loop.wheels.getFirst().getBlockPos());

    private static final class State {
        final Map<BlockPos, TrackBlockEntity> wheels = new HashMap<>();
        final Map<BlockPos, Direction.Axis> axes = new HashMap<>();
        final TrackRowIndex<BlockPos, Row> rows = new TrackRowIndex<>();
        final Map<Row, List<Loop>> rowLoops = new HashMap<>();
        /** Parked-contact caches per simulated body; dropped when the body's loops change. */
        final Map<Object, TrackPhysics.ContactCache> contacts = new HashMap<>();
        /** All loops, including those beyond the per-vehicle limit (inactive but still displayed). */
        List<Loop> loops = List.of();
        /** Active loops grouped by simulated body, recomputed only on rebuild. */
        Map<Object, List<Loop>> bodies = Map.of();
        /** Wheels placed by a player and not yet seen by a body-limit check, with the game tick of placement. */
        final Map<BlockPos, Placement> placements = new HashMap<>();
    }

    private record Placement(java.util.UUID player, long tick) { }

    /** A placement not picked up by a rebuild within this many ticks is forgotten. */
    private static final long PLACEMENT_MEMORY_TICKS = 100;

    public static final class Loop {
        final List<TrackBlockEntity> wheels;
        final Object body;
        final Direction.Axis axis;
        final TrackSize size;
        final double radiusScale;
        final Row row;
        /** False when the loop exceeds the per-vehicle loop/wheel limit; it then gets no physics or power. */
        boolean active = true;
        TrackBlockEntity driver;
        double rpm;
        double budget;
        double forceLimit;
        double actualSpeed;
        double baseCoefficient;
        Vec3 straightHeading;
        private long validTick = Long.MIN_VALUE;
        private boolean validCache;

        Loop(List<TrackBlockEntity> wheels, Row row) {
            this.wheels = List.copyOf(wheels);
            this.row = row;
            this.body = row.body;
            this.axis = row.axis;
            this.size = wheels.getFirst().track().size;
            this.radiusScale = TrackTopology.radiusScale(wheels.stream().map(wheel -> new TrackTopology.Wheel(
                    axis == Direction.Axis.X ? wheel.getBlockPos().getZ() : wheel.getBlockPos().getX(),
                    wheel.getBlockPos().getY(), wheel.track().end, wheel.track().size)).toList());
            this.baseCoefficient = wheels.stream().mapToDouble(wheel -> (wheel.track().end ? 4 : 2) * size.stress).sum();
        }

        double radius(boolean end) { return size.radius(end) * radiusScale; }

        void revalidate() { validTick = Long.MIN_VALUE; }

        /** Full membership check at most once per game tick; body removal is checked on every call. */
        boolean valid(ServerLevel level) {
            long now = level.getGameTime();
            if (validTick == now) return validCache;
            validTick = now;
            validCache = wheels.stream().allMatch(wheel ->
                    !wheel.isRemoved() && level.hasChunkAt(wheel.getBlockPos())
                            && level.getBlockEntity(wheel.getBlockPos()) == wheel
                            && level.getBlockState(wheel.getBlockPos()).getBlock() == wheel.track()
                            && wheel.getBlockState().getValue(TrackBlock.AXIS) == axis
                            && java.util.Objects.equals(TrackBody.at(level, wheel.getBlockPos()), body));
            return validCache;
        }
    }

    private record Row(Object body, Direction.Axis axis, int across, int height) { }

    private TrackSystem() { }


    public static void touch(TrackBlockEntity wheel) {
        if (!(wheel.getLevel() instanceof ServerLevel level)) return;
        State state = LEVELS.computeIfAbsent(level, ignored -> new State());
        BlockPos pos = wheel.getBlockPos();
        if (state.wheels.put(pos, wheel) != wheel) state.rows.markPosition(pos);
        Direction.Axis axis = wheel.getBlockState().getValue(TrackBlock.AXIS);
        Direction.Axis previous = state.axes.put(pos, axis);
        if (previous != null && previous != axis) state.rows.markPosition(pos);
    }

    /**
     * Remembers who placed {@code wheel} so that, if it pushes its vehicle over the
     * per-vehicle limit, the limit message goes to that player.
     */
    public static void placed(TrackBlockEntity wheel, java.util.UUID player) {
        if (!(wheel.getLevel() instanceof ServerLevel level) || player == null) return;
        LEVELS.computeIfAbsent(level, ignored -> new State()).placements.put(
                wheel.getBlockPos().immutable(), new Placement(player, level.getGameTime()));
    }

    /** Marks only the row(s) containing {@code pos} for rebuilding. */
    public static void invalidate(Level level, BlockPos pos) {
        State state = level == null ? null : LEVELS.get(level);
        if (state != null) state.rows.markPosition(pos.immutable());
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { LEVELS.remove(event.getLevel()); }

    /** Terrain edits under a parked vehicle force its next physics step to probe the ground again. */
    @SubscribeEvent
    public static void blockChanged(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        State state = LEVELS.get(level);
        if (state == null || state.contacts.isEmpty()) return;
        for (TrackPhysics.ContactCache cache : state.contacts.values()) cache.blockChanged(event.getPos());
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        State state = LEVELS.get(level);
        if (state == null) return;
        state.wheels.entrySet().removeIf(entry -> {
            TrackBlockEntity wheel = entry.getValue();
            boolean gone = wheel.isRemoved() || !level.hasChunkAt(entry.getKey())
                    || level.getBlockEntity(entry.getKey()) != wheel;
            if (gone) {
                state.rows.markPosition(entry.getKey());
                state.axes.remove(entry.getKey());
            }
            return gone;
        });
        boolean rebuilt = state.rows.dirty();
        if (rebuilt) rebuild(level, state);
        boolean hasInput = false;
        boolean wasActive = false;
        for (Loop loop : state.loops) {
            if (!loop.active) continue;
            wasActive |= loop.driver != null;
            for (TrackBlockEntity wheel : loop.wheels) {
                if (wheel.track().end && Math.abs(wheel.getSpeed()) > 0.01) {
                    hasInput = true;
                    break;
                }
            }
        }
        if (TrackUpdatePolicy.shouldPrepare(rebuilt, hasInput, wasActive, level.getGameTime())) prepare(level, state);
        if (level.tickRateManager().runsNormally()) stepBodies(level, state, 0.05);
        long now = level.getGameTime();
        for (TrackBlockEntity wheel : state.wheels.values()) wheel.syncTrackData(now);
    }

    private static Row rowFor(ServerLevel level, State state, BlockPos pos) {
        TrackBlockEntity wheel = state.wheels.get(pos);
        if (wheel == null) return null;
        Direction.Axis axis = wheel.getBlockState().getValue(TrackBlock.AXIS);
        if (axis == Direction.Axis.Y) {
            detach(wheel, "axis");
            return null;
        }
        return new Row(TrackBody.at(level, pos), axis,
                axis == Direction.Axis.X ? pos.getX() : pos.getZ(), pos.getY());
    }

    private static void detach(TrackBlockEntity wheel, String status) {
        wheel.status = status;
        wheel.radiusScale = 1;
        wheel.setLoopPositions(List.of());
        wheel.setSyncRole(null, List.of());
    }

    /** Rebuilds only rows touched since the last rebuild, then re-applies the per-vehicle limit. */
    private static void rebuild(ServerLevel level, State state) {
        Set<Row> affected = state.rows.update(pos -> rowFor(level, state, pos));
        Set<Object> bodies = new HashSet<>();
        for (Row row : affected) {
            rebuildRow(state, row);
            if (row.body != null) bodies.add(row.body);
        }
        List<Loop> all = new ArrayList<>();
        state.rowLoops.values().forEach(all::addAll);
        all.sort(LOOP_ORDER);
        for (Object body : bodies) applyBodyLimit(level, state, all, body);
        long now = level.getGameTime();
        state.placements.values().removeIf(placement -> now - placement.tick() > PLACEMENT_MEMORY_TICKS);
        Map<Object, List<Loop>> simulated = new HashMap<>();
        for (Loop loop : all) {
            if (loop.active && loop.body != null)
                simulated.computeIfAbsent(loop.body, ignored -> new ArrayList<>()).add(loop);
        }
        simulated.replaceAll((body, loops) -> List.copyOf(loops));
        state.loops = List.copyOf(all);
        state.bodies = simulated;
        state.contacts.keySet().removeIf(body -> bodies.contains(body) || !simulated.containsKey(body));
    }

    private static void rebuildRow(State state, Row row) {
        List<Loop> previous = state.rowLoops.remove(row);
        List<TrackBlockEntity> wheels = state.rows.members(row).stream().map(state.wheels::get)
                .filter(java.util.Objects::nonNull).sorted(Comparator.comparing(TrackBlockEntity::getBlockPos)).toList();
        if (wheels.isEmpty()) return;
        Map<TrackTopology.Wheel, TrackBlockEntity> lookup = new HashMap<>();
        for (TrackBlockEntity wheel : wheels) {
            BlockPos pos = wheel.getBlockPos();
            lookup.put(new TrackTopology.Wheel(row.axis == Direction.Axis.X ? pos.getZ() : pos.getX(),
                    pos.getY(), wheel.track().end, wheel.track().size), wheel);
        }
        List<Loop> loops = new ArrayList<>();
        Set<TrackBlockEntity> connected = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (TrackTopology.Result result : TrackTopology.connect(new ArrayList<>(lookup.keySet()))) {
            List<TrackBlockEntity> members = result.wheels().stream().map(lookup::get).toList();
            if (!result.valid()) {
                for (TrackBlockEntity wheel : members) wheel.status = result.error();
                continue;
            }
            // Keep the existing loop (and its drive/heading state) when its wheels are unchanged.
            Loop loop = previous == null ? null : previous.stream()
                    .filter(candidate -> candidate.wheels.equals(members)).findFirst().orElse(null);
            if (loop == null) {
                loop = new Loop(members, row);
                for (TrackBlockEntity wheel : members) wheel.status = "connected";
            } else {
                loop.revalidate();
            }
            loops.add(loop);
            connected.addAll(members);
        }
        for (TrackBlockEntity wheel : wheels) {
            if (connected.contains(wheel)) continue;
            wheel.radiusScale = 1;
            wheel.setLoopPositions(List.of());
            wheel.setSyncRole(null, List.of());
        }
        for (Loop loop : loops) {
            TrackBlockEntity head = loop.wheels.getFirst();
            List<BlockPos> positions = loop.wheels.stream().map(TrackBlockEntity::getBlockPos).toList();
            for (TrackBlockEntity wheel : loop.wheels) {
                wheel.radiusScale = (float) loop.radiusScale;
                wheel.setLoopPositions(wheel == head ? positions : List.of());
                wheel.setSyncRole(head, loop.wheels);
            }
        }
        if (!loops.isEmpty()) state.rowLoops.put(row, List.copyOf(loops));
    }

    private static void applyBodyLimit(ServerLevel level, State state, List<Loop> all, Object body) {
        List<Loop> loops = all.stream().filter(loop -> java.util.Objects.equals(loop.body, body)).toList();
        boolean[] active = TrackBodyLimit.select(loops.stream().map(loop -> loop.wheels.size()).toList(),
                TrackConfig.MAX_LOOPS_PER_BODY.get(), TrackConfig.MAX_WHEELS_PER_BODY.get());
        boolean newlyStopped = false;
        for (int index = 0; index < loops.size(); index++) {
            Loop loop = loops.get(index);
            boolean wasActive = loop.active;
            if (wasActive && !active[index]) newlyStopped = true;
            loop.active = active[index];
            for (TrackBlockEntity wheel : loop.wheels) {
                if (!loop.active) {
                    wheel.status = "body_limit";
                    wheel.limitLoops = TrackConfig.MAX_LOOPS_PER_BODY.get();
                    wheel.limitWheels = TrackConfig.MAX_WHEELS_PER_BODY.get();
                } else if (!wasActive) {
                    wheel.status = "connected";
                }
            }
            if (!loop.active) {
                loop.driver = null;
                loop.rpm = 0;
                loop.budget = 0;
                loop.forceLimit = 0;
                loop.actualSpeed = 0;
                loop.straightHeading = null;
            }
        }
        // Consumed whether or not the vehicle stopped, so a later rebuild cannot blame them.
        List<java.util.UUID> recentPlacers = new ArrayList<>();
        for (Loop loop : loops) {
            for (TrackBlockEntity wheel : loop.wheels) {
                Placement placement = state.placements.remove(wheel.getBlockPos());
                if (placement != null) recentPlacers.add(placement.player());
            }
        }
        if (newlyStopped) notifyBodyLimit(level, loops, recentPlacers);
    }

    /**
     * Tells the player whose wheel pushed the vehicle over the limit why every track
     * stopped. Without such a placement (assembly, or a reload of a vehicle already
     * over it) everyone who placed its wheels is told instead.
     */
    private static void notifyBodyLimit(ServerLevel level, List<Loop> loops, List<java.util.UUID> recentPlacers) {
        int wheelCount = loops.stream().mapToInt(loop -> loop.wheels.size()).sum();
        net.minecraft.network.chat.Component message =
                com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(
                        net.minecraft.network.chat.Component.translatable(
                                "message.moveearth_addtional.track.body_limit",
                                loops.size(), wheelCount,
                                TrackConfig.MAX_LOOPS_PER_BODY.get(), TrackConfig.MAX_WHEELS_PER_BODY.get()));
        List<java.util.UUID> allPlacers = loops.stream().flatMap(loop -> loop.wheels.stream())
                .map(wheel -> wheel.placer).toList();
        TrackBodyLimit.limitRecipients(recentPlacers, allPlacers).stream()
                .map(id -> level.getServer().getPlayerList().getPlayer(id))
                .filter(java.util.Objects::nonNull)
                .forEach(player -> player.sendSystemMessage(message));
    }

    private static void prepare(ServerLevel level, State state) {
        for (var wheel : state.wheels.values()) {
            wheel.beltSpeed = 0;
            wheel.allocatedSU = 0;
        }
        for (Loop loop : state.loops) {
            loop.budget = 0;
            loop.forceLimit = 0;
            loop.rpm = 0;
            loop.driver = null;
            if (!loop.valid(level)) {
                state.rows.markRow(loop.row);
                continue;
            }
            if (!loop.active) continue;
            List<TrackBlockEntity> powered = loop.wheels.stream().filter(wheel -> wheel.track().end
                    && Math.abs(wheel.getSpeed()) > 0.01).toList();
            if (powered.isEmpty()) {
                loop.wheels.forEach(wheel -> wheel.status = loop.body == null ? "assemble" : "no_power");
                continue;
            }
            TrackBlockEntity driver = powered.getFirst();
            if (powered.stream().anyMatch(wheel -> Math.abs(wheel.getSpeed() - driver.getSpeed()) > 0.01)) {
                loop.wheels.forEach(wheel -> wheel.status = "input_conflict");
                continue;
            }
            loop.driver = driver;
            double rpm = driver.getSpeed();
            loop.budget = Math.abs(rpm) * TrackConfig.REDSTONE_POWER.get();
                // Average all physics samples in the window rather than taking the last tick's
                // load. Unsampled ticks must not periodically clear a moving driver's stress.
                if (TrackUpdatePolicy.due(level.getGameTime(), driver.getBlockPos().hashCode(), 5)
                        && driver.measuredTime > 0) {
                    driver.usedSU = (float) (driver.measuredSUTime / driver.measuredTime);
                    driver.requiredSU = (float) (driver.measuredRequiredSUTime / driver.measuredTime);
                    driver.measuredSUTime = 0;
                    driver.measuredRequiredSUTime = 0;
                    driver.measuredTime = 0;
                }
                driver.usedSU = (float) Math.min(loop.budget, driver.usedSU);
                loop.rpm = rpm;
                loop.forceLimit = TrackMath.forceLimit(loop.budget, loop.rpm, loop.size,
                        TrackConfig.POWER_PER_SU.get(), TrackConfig.MAX_TORQUE.get(), TrackConfig.speedScale())
                        / loop.radiusScale;
                for (TrackBlockEntity wheel : loop.wheels) {
                    wheel.beltSpeed = (float) (loop.body == null
                            ? TrackMath.speed(loop.rpm, loop.radius(true), TrackConfig.speedScale()) : loop.actualSpeed);
                    wheel.allocatedSU = (float) loop.budget;
                    wheel.usedSU = driver.usedSU;
                    wheel.requiredSU = driver.requiredSU;
                    wheel.status = loop.body == null ? "assemble" : "ready";
                }
        }
    }

    private static void stepBodies(ServerLevel level, State state, double dt) {
        state.bodies.forEach((key, loops) -> {
            List<Loop> valid = loops;
            for (Loop loop : loops) {
                if (loop.valid(level)) continue;
                valid = loops.stream().filter(candidate -> candidate.valid(level)).toList();
                break;
            }
            if (valid.isEmpty()) return;
            var body = TrackBody.resolve(level, key);
            if (body == null) return;
            TrackPhysics.step(level, body, valid, dt,
                    state.contacts.computeIfAbsent(key, ignored -> new TrackPhysics.ContactCache()));
        });
    }
}
