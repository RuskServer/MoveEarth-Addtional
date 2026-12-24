package com.ruskserver.moveearth_addtional.shipyard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Unit offsets, ordered faces first, then edges and finally corners. */
public final class BlockContacts {
    private BlockContacts() {}

    static final List<BlockPos> FACES = Arrays.stream(Direction.values())
            .map(d -> BlockPos.ZERO.relative(d)).toList();
    static final List<BlockPos> ALL = contacts();
    private static final List<BlockPos> YZ = plane(Direction.Axis.X);
    private static final List<BlockPos> XZ = plane(Direction.Axis.Y);
    private static final List<BlockPos> XY = plane(Direction.Axis.Z);

    private static List<BlockPos> contacts() {
        var offsets = new ArrayList<>(FACES);
        for (int distance = 2; distance <= 3; distance++) {
            for (var pos : BlockPos.betweenClosed(-1, -1, -1, 1, 1, 1)) {
                if (pos.distManhattan(BlockPos.ZERO) == distance) offsets.add(pos.immutable());
            }
        }
        return List.copyOf(offsets);
    }

    private static List<BlockPos> plane(Direction.Axis axis) {
        return ALL.stream().filter(p -> p.get(axis) == 0).toList();
    }

    public static List<BlockPos> inPlane(Direction face) {
        return switch (face.getAxis()) {
            case X -> YZ;
            case Y -> XZ;
            case Z -> XY;
        };
    }
}
