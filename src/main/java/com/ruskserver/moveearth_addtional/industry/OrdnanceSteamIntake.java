package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

final class OrdnanceSteamIntake {
    static final IntegerProperty FACES = IntegerProperty.create("steam_faces", 0, 15);

    private OrdnanceSteamIntake() {}

    static int face(Direction direction) { return 1 << direction.get2DDataValue(); }

    static int mask(BlockState state) {
        if (state.getBlock() instanceof OrdnanceBlock) return face(OrdnanceBlock.steamIntake(state));
        if (!state.hasProperty(FACES)) return 0;
        int mask = state.getValue(FACES);
        if (mask == 0 && state.is(SteamOrdnance.STEAM_INPUT.get()))
            return face(state.getValue(HorizontalDirectionalBlock.FACING));
        return mask;
    }

    static boolean accepts(int mask, Direction direction) {
        return direction.getAxis().isHorizontal() && (mask & face(direction)) != 0;
    }

    static Direction[] directions(int mask) {
        var result = new Direction[Integer.bitCount(mask)];
        int i = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (accepts(mask, direction)) result[i++] = direction;
        }
        return result;
    }
}
