package com.ruskserver.moveearth_addtional.config;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Material aliases for the ore inspection commands. */
public final class RegionResourceConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.ConfigValue<List<? extends String>> OVERRIDES;
    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("regionResources");
        OVERRIDES = BUILDER.comment("Ore feature aliases in the form <id>=<material>.")
                .defineList("materialOverrides", List.of("minecraft:coal=coal"),
                        () -> "", entry -> entry instanceof String line && line.contains("="));
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    private RegionResourceConfig() {}

    public static List<String> materialOverrides() {
        return SPEC.isLoaded() ? List.copyOf(OVERRIDES.get()) : List.of();
    }
}
