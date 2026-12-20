package com.ruskserver.moveearth_addtional.industry;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Notify cached port consumers only after the new membership is visible. */
final class AssemblyUpdates {
    private AssemblyUpdates() {}

    static void changed(Level level, BlockPos pos) {
        level.invalidateCapabilities(pos);
    }

    static void changed(Level level, LongSet before, LongSet after) {
        invalidateDifference(level, before, after);
        invalidateDifference(level, after, before);
    }

    private static void invalidateDifference(Level level, LongSet source, LongSet other) {
        var it = source.iterator();
        while (it.hasNext()) {
            long pos = it.nextLong();
            if (!other.contains(pos)) changed(level, BlockPos.of(pos));
        }
    }
}
