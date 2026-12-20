package com.ruskserver.moveearth_addtional.nether;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Whether a Create fan blowing through lava reaches a block: the same current
 * that blasts items on a belt. The fan must face the block along a straight
 * line, its current must reach the block's face, and the air just before the
 * block must already carry the blasting type, i.e. have passed the lava.
 */
public final class LavaFanHeat {
    /** Create's default fan range; a fan further away cannot reach anyway. */
    private static final int MAX_DISTANCE = 20;

    private LavaFanHeat() { }

    public static boolean isHeated(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos neighbor = pos.relative(side);
            if (level.hasChunkAt(neighbor) && level.getFluidState(neighbor).is(net.minecraft.tags.FluidTags.LAVA)) return true;
        }
        return false;
    }

    /** A current that stops at the block's face reaches the block {@code distance} away. */
    static boolean reaches(float maxDistance, int distance) {
        return maxDistance >= distance - 1.0F - 0.001F;
    }
}
