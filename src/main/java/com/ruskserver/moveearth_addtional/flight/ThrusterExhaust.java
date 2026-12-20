package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.function.Predicate;

final class ThrusterExhaust {
    private ThrusterExhaust() {}

    static boolean clear(BlockPos outlet, Direction exhaust, boolean expanded, Predicate<BlockPos> occupied) {
        var front = outlet.relative(exhaust);
        if (!expanded) return !occupied.test(front);
        var across = exhaust.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        var other = exhaust.getAxis().isVertical() ? Direction.SOUTH : Direction.UP;
        // Keep the full 3x3 exhaust path clear even with the flush nozzle.
        for (int u = -1; u <= 1; u++) {
            for (int v = -1; v <= 1; v++) {
                if (occupied.test(front.relative(across, u).relative(other, v))) return false;
            }
        }
        return true;
    }
}
