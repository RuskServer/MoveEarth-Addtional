package com.ruskserver.lunar.api;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Extra cells written by a block during placement, keyed by their offset from the primary cell. */
public interface LunarPlacementFootprint {
    /** Intended primary state, even when a secondary cell prevents placing the assembly. */
    default BlockState intendedPlacementState(BlockPlaceContext context) {
        return null;
    }

    static boolean withinWorldBorder(Level level, BlockPos pos) {
        var visible = LunarShips.projectBacking(level, Vec3.atCenterOf(pos)).map(BlockPos::containing).orElse(pos);
        return level.getWorldBorder().isWithinBounds(visible);
    }

    Map<BlockPos, BlockState> additionalPlacementCells(BlockPlaceContext context, BlockState primary);
}
