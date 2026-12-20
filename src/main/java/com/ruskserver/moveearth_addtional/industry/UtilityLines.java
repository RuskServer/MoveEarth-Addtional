package com.ruskserver.moveearth_addtional.industry;

/** Power remains a service type, but only pipes can share a block. */
public final class UtilityLines {
    public static final int STEAM = 1, WATER = 2, POWER = 4, CHEMICAL = 8;
    public static final int PIPE_MASK = STEAM | WATER | CHEMICAL;
    private UtilityLines() {}

    public static boolean addsOne(int before, int after) {
        return before != 0 && (after & before) == before && (after & ~PIPE_MASK) == 0 && Integer.bitCount(before ^ after) == 1;
    }

    public static int serviceLines(boolean power, boolean reel, boolean intake) {
        if (power) return POWER;
        if (reel) return intake ? STEAM : WATER | CHEMICAL;
        return intake ? WATER | CHEMICAL : WATER | CHEMICAL | STEAM;
    }

    public static boolean accepts(int channel, boolean water) {
        return water ? channel == WATER : channel == CHEMICAL;
    }
}
