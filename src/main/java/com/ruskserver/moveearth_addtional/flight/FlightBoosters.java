package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

final class FlightBoosters {
    static final int MAX_ENGINES = 32;
    private static final int MAX_FUEL_BLOCKS = 4;
    static final int MAX_BURN_TICKS = MAX_FUEL_BLOCKS * BoosterFuel.BURN_TICKS;
    private static final double THRUST = 2400;

    record Engine(BlockPos cell, Direction exhaust, List<BlockPos> fuel, boolean blocked, boolean shared) {}
    record Result(Vec3 force, int ready, int burning, int unavailable, int longest, boolean waitingForStorage) {}

    static final class Ignition {
        private boolean pressed;
        private long deadline = Long.MIN_VALUE;

        void input(boolean down, long time) {
            if (down && !pressed) deadline = time + 8;
            pressed = down;
        }

        boolean requested(long time) { return time <= deadline; }

        void finish() { deadline = Long.MIN_VALUE; }
    }

    private FlightBoosters() {}

    static List<Engine> scan(Map<BlockPos, BlockState> blocks) {
        var candidates = new ArrayList<Engine>();
        var claims = new HashMap<BlockPos, Integer>();
        var entries = blocks.entrySet().stream().filter(entry -> entry.getValue().is(ModBlocks.SHIP_BOOSTER.get()))
                .sorted(Map.Entry.comparingByKey()).toList();
        for (var entry : entries) {
            var cell = entry.getKey();
            var exhaust = entry.getValue().getValue(BlockStateProperties.FACING);
            var fuel = linkedCases(cell, exhaust, slot -> {
                var state = blocks.get(slot);
                return state != null && state.getBlock() instanceof BoosterFuelBlock;
            });
            for (BlockPos slot : fuel) claims.merge(slot, 1, Integer::sum);
            candidates.add(new Engine(cell, exhaust, fuel, blocks.containsKey(cell.relative(exhaust)), false));
        }
        return candidates.stream().map(engine -> new Engine(engine.cell(), engine.exhaust(), engine.fuel(),
                engine.blocked(), engine.fuel().stream().anyMatch(cell -> claims.get(cell) > 1))).toList();
    }

    static List<BlockPos> linkedCases(BlockPos cell, Direction exhaust, java.util.function.Predicate<BlockPos> casing) {
        var fuel = new ArrayList<BlockPos>(MAX_FUEL_BLOCKS);
        // The straight line behind the booster is authoritative. AXIS only orients the casing model.
        for (int i = 1; i <= MAX_FUEL_BLOCKS; i++) {
            var slot = cell.relative(exhaust.getOpposite(), i);
            if (!casing.test(slot)) break;
            fuel.add(slot);
        }
        return List.copyOf(fuel);
    }

    static Result apply(LunarForceController.Frame frame, FlightAirframe airframe,
                        List<Engine> engines, boolean ignite, List<FlightVisualPackets.Jet> exhaust,
                        FlightBurnData data, FlightBurnData.Hull hull) {
        if (engines.isEmpty() && hull == null) return new Result(Vec3.ZERO, 0, 0, 0, 0, false);
        int ready = 0, burning = 0, unavailable = 0, longest = 0, chargedUnavailable = 0;
        boolean waitingForStorage = false;
        Vec3 total = Vec3.ZERO;
        var transform = frame.transform();
        if (hull == null) hull = new FlightBurnData.Hull();
        Map<BlockPos, FlightBurnData.Burn> previous = Map.copyOf(hull.burns);
        hull.burns.clear();
        int slots = previous.size();
        for (var engine : engines) {
            var burn = previous.get(engine.cell());
            if (burn != null && burn.exhaust() != engine.exhaust()) burn = null;
            BoosterFuel active = null;
            boolean pendingStorage = false;
            int ticks = 0;
            for (var cell : engine.fuel()) {
                var backing = frame.backingOrigin().offset(cell);
                if (!frame.level().hasChunkAt(backing)) {
                    pendingStorage = true;
                    break;
                }
                if (!(frame.level().getBlockEntity(backing) instanceof BoosterFuel fuel)) {
                    if (frame.level().getBlockState(backing).getBlock() instanceof BoosterFuelBlock) pendingStorage = true;
                    continue;
                }
                if (fuel.remaining() <= 0) continue;
                if (active == null) active = fuel;
                ticks += fuel.remaining();
            }
            if (pendingStorage) {
                if (burn != null) hull.burns.put(engine.cell(),burn);
                else if (ignite && !engine.blocked() && !engine.shared() && slots < MAX_ENGINES) waitingForStorage = true;
                unavailable++;
                chargedUnavailable = Math.max(chargedUnavailable,burn == null ? ticks : burn.ticks());
                continue;
            }
            if (active == null || engine.shared() || burn == null && (engine.blocked() || slots >= MAX_ENGINES)) {
                unavailable++;
                chargedUnavailable = Math.max(chargedUnavailable,ticks);
                continue;
            }
            var normal = Vec3.atLowerCornerOf(engine.exhaust().getNormal());
            var mount = Vec3.atCenterOf(engine.cell());
            var nozzle = mount.add(normal.scale(.5));
            var direction = transform.toWorld(normal).subtract(transform.origin());
            var visible = transform.toWorld(nozzle);
            boolean blocked = engine.blocked() || terrainBlocksExhaust(direction, () -> frame.level().clip(new ClipContext(
                    visible.add(direction.scale(.015)), visible.add(direction.scale(.60)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                    .getType() != HitResult.Type.MISS);
            if (burn == null) {
                if (blocked) {
                    chargedUnavailable = Math.max(chargedUnavailable,ticks);
                    unavailable++;
                    continue;
                }
                if (!ignite) {
                    ready++;
                    longest = Math.max(longest, ticks);
                    continue;
                }
                burn = new FlightBurnData.Burn(engine.exhaust(), ticks);
                slots++;
            }

            active.burn();
            int remaining = Math.min(burn.ticks(), ticks) - 1;
            if (remaining > 0) hull.burns.put(engine.cell(), new FlightBurnData.Burn(engine.exhaust(), remaining));
            longest = Math.max(longest, remaining);
            burning++;
            if (blocked) continue;
            airframe.markBoosting();
            airframe.exhaust(engine.cell(), engine.exhaust(), 1);
            var force = direction.scale(-THRUST);
            airframe.engine(mount, nozzle, force);
            total = total.add(force);
            if (exhaust != null) exhaust.add(new FlightVisualPackets.Jet(engine.cell(), engine.exhaust(), 255, true));
        }
        if (!previous.equals(hull.burns)) data.update(frame.id(), hull);
        return new Result(total, ready, burning, unavailable,
                ready + burning == 0 ? chargedUnavailable : longest, waitingForStorage);
    }

    static boolean terrainBlocksExhaust(Vec3 exhaust, BooleanSupplier obstruction) {
        // A launch nozzle can be close to the pad. Hull blocks over its outlet are checked separately.
        boolean towardGround = -exhaust.y > Math.max(Math.abs(exhaust.x), Math.abs(exhaust.z));
        return !towardGround && obstruction.getAsBoolean();
    }
}
