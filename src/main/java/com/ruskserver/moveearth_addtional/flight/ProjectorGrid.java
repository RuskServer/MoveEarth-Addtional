package com.ruskserver.moveearth_addtional.flight;

import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ProjectorGrid {
    static final int UNKNOWN = -1, MISMATCH = 0, MATCH = 1;

    static Iterable<BlockPos> plane(BlockPos pos, Direction facing) {
        var axis = facing.getAxis();
        int x = axis == Direction.Axis.X ? 0 : 1;
        int y = axis == Direction.Axis.Y ? 0 : 1;
        int z = axis == Direction.Axis.Z ? 0 : 1;
        return BlockPos.betweenClosed(pos.offset(-x,-y,-z), pos.offset(x,y,z));
    }

    static int inspect(BlockPos center, Direction facing, ToIntFunction<BlockPos> check) {
        int result = MATCH;
        for (var cell : plane(center, facing)) {
            if (cell.equals(center)) continue;
            int value = check.applyAsInt(cell);
            if (value == MISMATCH) return MISMATCH;
            if (value == UNKNOWN) result = UNKNOWN;
        }
        return result;
    }
}
