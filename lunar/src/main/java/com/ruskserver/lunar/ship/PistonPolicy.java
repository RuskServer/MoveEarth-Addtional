package com.ruskserver.lunar.ship;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

public final class PistonPolicy {
    public static boolean allow(boolean vanilla, BlockGetter level, BlockPos base,
                                BlockPos start, Direction motion, List<BlockPos> moved,
                                List<BlockPos> destroyed) {
        if (!vanilla) {
            return false;
        }
        if (ShipyardCircuit.crossesBackingBoundary(level, base, start)) {
            return false;
        }
        for (BlockPos pos : moved) {
            if (ShipyardCircuit.crossesBackingBoundary(level, base, pos)
                    || ShipyardCircuit.crossesBackingBoundary(level, base, pos.relative(motion))) {
                return false;
            }
        }
        for (BlockPos pos : destroyed) {
            if (ShipyardCircuit.crossesBackingBoundary(level, base, pos)) {
                return false;
            }
        }
        return true;
    }
}
