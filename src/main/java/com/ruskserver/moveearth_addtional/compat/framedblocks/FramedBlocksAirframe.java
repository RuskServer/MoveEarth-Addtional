package com.ruskserver.moveearth_addtional.compat.framedblocks;

import com.ruskserver.lunar.api.LunarForceController;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import xfacthd.framedblocks.api.block.IFramedBlock;

/**
 * FramedBlocks-specific hull projections. Referenced only behind a ModList guard so the
 * class is never loaded when FramedBlocks is absent.
 */
public final class FramedBlocksAirframe {
    private FramedBlocksAirframe() {
    }

    /** Per-cell silhouette areas on the three axis planes for the framed blocks in the hull. */
    public static Map<BlockPos, double[]> projectedAreas(LunarForceController.Frame frame, Map<BlockPos, ?> cells) {
        Map<BlockPos, double[]> areas = new HashMap<>();
        for (BlockPos pos : cells.keySet()) {
            BlockState state = frame.blocks().get(pos);
            if (state == null || !(state.getBlock() instanceof IFramedBlock)) continue;
            VoxelShape shape = state.getCollisionShape(frame.level(), pos.offset(frame.backingOrigin()));
            if (shape.isEmpty()) continue;
            areas.put(pos, FramedAreaMath.silhouetteAreas(shape.toAabbs()));
        }
        return areas;
    }
}
