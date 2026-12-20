package com.ruskserver.moveearth_addtional.compat.framedblocks;

import com.ruskserver.lunar.api.LunarBlockMass;
import com.ruskserver.lunar.api.LunarShips;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import xfacthd.framedblocks.api.block.blockentity.FramedBlockEntity;

/**
 * Mass of framed blocks follows their camo (inner) block instead of the flat modded default.
 * Registered only when FramedBlocks is loaded; the revision rides the backing content
 * revision so camo edits rebuild the hull physics even though the block state is unchanged.
 */
public final class FramedCamoMass implements LunarBlockMass {
    @Override
    public long revision(ServerLevel level, BoundingBox box) {
        return LunarShips.backingContentRevision(level, new BlockPos(box.minX(), box.minY(), box.minZ()));
    }

    @Override
    public double addedMass(ServerLevel level, BlockPos pos) {
        return 0;
    }

    @Override
    public Double overrideMass(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof FramedBlockEntity framed)) return null;
        var content = framed.getCamo().getContent();
        if (content.isEmpty()) return null;
        BlockState inner = content.getAsBlockState();
        if (inner == null || inner.isAir()) return null;
        double mass = LunarShips.baseBlockMass(inner);
        // Fluids and other zero-mass camos keep the flat default rather than turning non-solid.
        return mass > 0 ? mass : null;
    }
}
