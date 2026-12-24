package com.ruskserver.lunar;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client hull LoD thresholds and the server ship transmission range extension. */
public final class LunarConfig {
    public static final ModConfigSpec CLIENT_SPEC;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.BooleanValue HULL_LOD;
    public static final ModConfigSpec.IntValue HULL_FULL_RANGE;
    public static final ModConfigSpec.IntValue HULL_PROXY_RANGE;
    public static final ModConfigSpec.IntValue HULL_CULL_RANGE;
    public static final ModConfigSpec.IntValue HULL_SHADOW_RANGE;
    public static final ModConfigSpec.IntValue SHIP_RANGE_CHUNKS;

    private static final ModConfigSpec.IntValue FAR_SHIP_RANGE;
    public static int farShipRange() { return SERVER_SPEC.isLoaded()?FAR_SHIP_RANGE.get():600; }

    static {
        var client = new ModConfigSpec.Builder();
        HULL_LOD = client.comment("Enable distance-based level of detail for Lunar hull rendering.")
                .define("hullLodEnabled", true);
        HULL_FULL_RANGE = client.comment("Full-detail hull rendering distance in blocks.")
                .defineInRange("hullFullRange", 96, 8, 1024);
        HULL_PROXY_RANGE = client.comment("Beyond the full range, hulls draw as 2-block hull cells up to this distance in blocks.")
                .defineInRange("hullProxyRange", 192, 8, 2048);
        HULL_CULL_RANGE = client.comment("Hulls beyond this distance in blocks are not drawn at all.")
                .defineInRange("hullCullRange", 600, 8, 4096);
        HULL_SHADOW_RANGE = client.comment("Only ships within this distance in blocks cast hull shadows. 0 disables hull shadows.")
                .defineInRange("hullShadowRange", 96, 0, 1024);
        CLIENT_SPEC = client.build();

        var server = new ModConfigSpec.Builder();
        SHIP_RANGE_CHUNKS = server.comment("Extends the chunk range in which Lunar ships stay loaded and are sent to clients beyond the server view distance. 0 follows the server view distance. Raising this increases server physics load.",
                "Example: 19 keeps ships active and visible out to roughly 300 blocks.")
                .defineInRange("shipRangeChunks", 0, 0, 64);
        FAR_SHIP_RANGE = server.comment("Display-only hulls, in blocks. Zero disables the distant stream.").defineInRange("farShipRange",600,0,1024);
        SERVER_SPEC = server.build();
    }

    private LunarConfig() {}

    /** Config reads that tolerate being called before the config file is loaded (tests, early startup). */
    public static boolean hullLod() {
        try { return HULL_LOD.get(); } catch (IllegalStateException notLoaded) { return true; }
    }

    public static int hullFullRange() {
        try { return HULL_FULL_RANGE.get(); } catch (IllegalStateException notLoaded) { return 96; }
    }

    public static int hullProxyRange() {
        try { return HULL_PROXY_RANGE.get(); } catch (IllegalStateException notLoaded) { return 192; }
    }

    public static int hullCullRange() {
        try { return HULL_CULL_RANGE.get(); } catch (IllegalStateException notLoaded) { return 600; }
    }

    public static int hullShadowRange() {
        try { return HULL_SHADOW_RANGE.get(); } catch (IllegalStateException notLoaded) { return 96; }
    }

    public static int shipRangeChunks() {
        try { return SHIP_RANGE_CHUNKS.get(); } catch (IllegalStateException notLoaded) { return 0; }
    }
}
