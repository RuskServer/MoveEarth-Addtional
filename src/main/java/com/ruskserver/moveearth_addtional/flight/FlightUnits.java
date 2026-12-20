package com.ruskserver.moveearth_addtional.flight;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock.PART;
import static com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock.offset;

/** Resolve actual members, never flood-fill adjacent devices of the same type. */
public final class FlightUnits {
    private FlightUnits() {}

    static boolean intactTurret(Level level, BlockPos root, BlockState state) {
        for (int i = 0; i < 27; i++) {
            var cell = root.offset(offset(i));
            if (!level.hasChunkAt(cell) || level.getBlockState(cell) != state.setValue(PART, i)) return false;
        }
        return true;
    }

    public static List<BlockPos> members(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof TurretDisplayBlock) {
            var root = pos.subtract(offset(state.getValue(PART)));
            var cells = new ArrayList<BlockPos>(27);
            for (int i = 0; i < 27; i++) {
                var cell = root.offset(offset(i));
                if (!level.hasChunkAt(cell)) return List.of();
                if (level.getBlockState(cell) == state.setValue(PART, i)) cells.add(cell);
            }
            return cells;
        }
        if (state.getBlock() instanceof CargoProjectorBlock) {
            if (state.getValue(CargoProjectorBlock.ARRAY) == CargoProjectorBlock.SINGLE) return List.of(pos);
            var root = CargoProjectorBlock.controller(level, pos, state);
            if (root == null) return List.of();
            var cells = new ArrayList<BlockPos>(9);
            for (var cell : ProjectorGrid.plane(root, state.getValue(FACING))) {
                if (!level.hasChunkAt(cell)) return List.of();
                var part = level.getBlockState(cell);
                if (!CargoProjectorBlock.matches(state, part)
                        || part.getValue(CargoProjectorBlock.ARRAY) != (root.equals(cell)
                        ? CargoProjectorBlock.CENTER : CargoProjectorBlock.EDGE)) return List.of();
                cells.add(cell.immutable());
            }
            return cells;
        }
        if (!state.hasProperty(ThrusterNozzleBlock.FORMED) || !state.getValue(ThrusterNozzleBlock.FORMED))
            return List.of(pos);
        // Overlapping large thrusters can share a casing. Never silently dismantle both.
        List<BlockPos> found = List.of();
        for (var candidate : BlockPos.betweenClosed(pos.offset(-1,-1,-1), pos.offset(1,1,1))) {
            if (!level.hasChunkAt(candidate)) continue;
            var controller = level.getBlockState(candidate);
            if (!(controller.getBlock() instanceof ThrusterBlock engine) || engine.size() == ThrusterBlock.Size.SMALL)
                continue;
            var cells = engine.assembly(p -> level.hasChunkAt(p) ? level.getBlockState(p) : null,
                    candidate.immutable(), controller.getValue(FACING));
            if (!cells.contains(pos)) continue;
            if (!found.isEmpty()) return List.of();
            found = cells;
        }
        if (found.size() <= 2) return found;
        // Two controller centers may be two cells apart. Keep common casing in place.
        var center = found.getFirst();
        var others = new ArrayList<List<BlockPos>>();
        for (var candidate : BlockPos.betweenClosed(center.offset(-2,-2,-2), center.offset(2,2,2))) {
            if (candidate.equals(center) || !level.hasChunkAt(candidate)) continue;
            var controller = level.getBlockState(candidate);
            if (!(controller.getBlock() instanceof ThrusterBlock engine) || engine.size() != ThrusterBlock.Size.LARGE)
                continue;
            others.add(engine.assembly(p -> level.hasChunkAt(p) ? level.getBlockState(p) : null,
                    candidate.immutable(), controller.getValue(FACING)));
        }
        return exclusive(pos, found, others);
    }

    static List<BlockPos> exclusive(BlockPos target, List<BlockPos> selected, List<List<BlockPos>> neighbors) {
        if (!selected.contains(target)) return List.of();
        if (neighbors.isEmpty()) return selected;
        var remaining = new ArrayList<>(selected);
        for (var other : neighbors) remaining.removeAll(other);
        return remaining.contains(target) ? remaining : List.of();
    }
}
