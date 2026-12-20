package com.ruskserver.lunar.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Supplemental block mass supplied by an integration, queried on the server thread. */
public interface LunarBlockMass {
    /** Changes whenever the mass contribution in this backing region changes. */
    long revision(ServerLevel level, BoundingBox backingBounds);

    double addedMass(ServerLevel level, BlockPos backingBlock);

    /**
     * Full base-mass override for the block at the backing position, replacing the default
     * mass pipeline result before {@link #addedMass} is applied, or null to keep the default.
     * Unlike addedMass this may lower the mass, for blocks whose weight depends on block
     * entity data such as FramedBlocks camo contents.
     */
    default Double overrideMass(ServerLevel level, BlockPos backingBlock) {
        return null;
    }
}
