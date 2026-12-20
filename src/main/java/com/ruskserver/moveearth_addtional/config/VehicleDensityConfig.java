package com.ruskserver.moveearth_addtional.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Limits the number of nearby Lunar hulls created by MoveEarth. */
public final class VehicleDensityConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue ENABLED = BUILDER.define("enabled", true);
    private static final ModConfigSpec.IntValue RADIUS = BUILDER.defineInRange("radius", 128, 16, 2048);
    private static final ModConfigSpec.IntValue MAX_BODIES = BUILDER.defineInRange("maxBodies", 64, 1, 4096);
    public static final ModConfigSpec.BooleanValue CLEANUP = BUILDER.define("cleanupCorelessHulls", true);
    public static final ModConfigSpec.IntValue CLEANUP_GRACE = BUILDER.defineInRange("cleanupGraceSeconds", 60, 10, 3600);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private VehicleDensityConfig() {}

    public static boolean bodyDensityEnabled() { return ENABLED.getAsBoolean(); }
    public static int bodyDensityRadius() { return RADIUS.getAsInt(); }
    public static int bodyDensityMax() { return MAX_BODIES.getAsInt(); }
}
