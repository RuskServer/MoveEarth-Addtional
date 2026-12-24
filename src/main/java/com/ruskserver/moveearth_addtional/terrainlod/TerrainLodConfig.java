package com.ruskserver.moveearth_addtional.terrainlod;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server sampling budget and client terrain-LoD render settings. Nothing is ever generated. */
public final class TerrainLodConfig {
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;
    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue RADIUS_BLOCKS;
    private static final ModConfigSpec.IntValue BUDGET_MICROS;
    private static final ModConfigSpec.BooleanValue CLIENT_ENABLED;
    private static final ModConfigSpec.IntValue FINE_RANGE;
    private static final ModConfigSpec.IntValue DRAW_RANGE;

    static {
        var server = new ModConfigSpec.Builder();
        ENABLED = server.comment("Enable terrain LoD sampling and transmission. Only already-generated chunks are read; nothing is ever generated.")
                .define("enabled", true);
        RADIUS_BLOCKS = server.comment("Sampling radius around each player in blocks.")
                .defineInRange("radiusBlocks", 1000, 64, 2048);
        BUDGET_MICROS = server.comment("Per-tick server time budget for terrain sampling in microseconds.")
                .defineInRange("budgetMicros", 2000, 100, 20000);
        SERVER_SPEC = server.build();

        var client = new ModConfigSpec.Builder();
        CLIENT_ENABLED = client.comment("Render distant terrain impostor meshes built from server-sent cells.")
                .define("enabled", true);
        FINE_RANGE = client.comment("Within this distance in blocks, impostor quads use one cell each; beyond, 2x2 cells are merged.")
                .defineInRange("fineRange", 256, 32, 1024);
        DRAW_RANGE = client.comment("Impostor regions beyond this distance in blocks are not drawn.")
                .defineInRange("drawRange", 1000, 64, 2048);
        CLIENT_SPEC = client.build();
    }

    private TerrainLodConfig() {}

    public static boolean enabled() {
        try { return ENABLED.get(); } catch (IllegalStateException notLoaded) { return true; }
    }

    public static int radiusBlocks() {
        try { return RADIUS_BLOCKS.get(); } catch (IllegalStateException notLoaded) { return 1000; }
    }

    public static int budgetMicros() {
        try { return BUDGET_MICROS.get(); } catch (IllegalStateException notLoaded) { return 2000; }
    }

    public static boolean clientEnabled() {
        try { return CLIENT_ENABLED.get(); } catch (IllegalStateException notLoaded) { return true; }
    }

    public static int fineRange() {
        try { return FINE_RANGE.get(); } catch (IllegalStateException notLoaded) { return 256; }
    }

    public static int drawRange() {
        try { return DRAW_RANGE.get(); } catch (IllegalStateException notLoaded) { return 1000; }
    }
}
