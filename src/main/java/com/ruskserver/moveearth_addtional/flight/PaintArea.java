package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Inclusive block bounds. For even widths the hit quadrant chooses the extra row and column. */
public record PaintArea(BlockPos min, BlockPos max) {
    public static PaintArea at(BlockPos pos, Direction face, Vec3 hit, int width) {
        int n = Math.clamp(width, 1, 5);
        var normal = face.getAxis();
        int x = offset(normal == Direction.Axis.X, hit.x - pos.getX(), n);
        int y = offset(normal == Direction.Axis.Y, hit.y - pos.getY(), n);
        int z = offset(normal == Direction.Axis.Z, hit.z - pos.getZ(), n);
        var low = pos.offset(x,y,z);
        return new PaintArea(low, low.offset(normal == Direction.Axis.X ? 0 : n-1,
                normal == Direction.Axis.Y ? 0 : n-1, normal == Direction.Axis.Z ? 0 : n-1));
    }

    private static int offset(boolean fixed, double fraction, int width) {
        return fixed ? 0 : -width/2 + (width%2 == 0 && fraction >= .5 ? 1 : 0);
    }

    public boolean contains(BlockPos p) {
        return p.getX() >= min.getX() && p.getX() <= max.getX()
            && p.getY() >= min.getY() && p.getY() <= max.getY()
            && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }
}
