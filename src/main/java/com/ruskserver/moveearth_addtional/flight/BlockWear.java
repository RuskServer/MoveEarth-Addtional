package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;

/** Minecraft block durability in integer points. Independent of entity damage and visual effects. */
record BlockWear(int direct, int adjacent) {
    static final int EXPIRY = 200;
    static final BlockWear MALFUNCTION = new BlockWear(Integer.MAX_VALUE, 0);

    static BlockWear of(int caliber, AmmunitionDesign.Kind kind) {
        int points = Math.clamp(caliber / 5, 5, 90);
        return switch (kind) {
            case STANDARD -> new BlockWear(points, 0);
            case PIERCING -> new BlockWear(points + points / 2, 0);
            case BURST -> new BlockWear(points, points / 2);
        };
    }

    static int durability(float hardness) {
        if (!Float.isFinite(hardness) || hardness < 0 || hardness > 5) return 0;
        return Math.max(1, (int) Math.ceil(hardness * 10));
    }

    static boolean expired(long last, long now) {
        return now - last >= EXPIRY;
    }

    static boolean adjacentFace(Direction face, Direction offset) {
        return face != null && offset.getAxis() != face.getAxis();
    }
}
