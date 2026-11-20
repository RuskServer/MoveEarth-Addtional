package com.ruskserver.moveearth_addtional.plant;

import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.List;

public final class PlantConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ENABLED = B.comment("Enable mining plants. Disabling pauses new production/capture/dispatch, but existing cargo can still be redeemed.").define("enabled", true);
    public static final ModConfigSpec.BooleanValue AUTO = B.comment("Generate plants in loaded, unused custom-terrain resource regions; never overwrite claimed or constructed land.").define("automaticGeneration", true);
    public static final ModConfigSpec.IntValue SPACING = B.defineInRange("spacingChunks", 32, 8, 256);
    public static final ModConfigSpec.IntValue MAX_PLANTS = B.defineInRange("maximumPlants", 128, 1, 1024);
    public static final ModConfigSpec.IntValue PER_MINUTE = B.defineInRange("resourcesPerOpenMinute", 60, 1, 100000);
    public static final ModConfigSpec.IntValue STOCK = B.defineInRange("stockCapacity", 4096, 1, 1000000);
    public static final ModConfigSpec.IntValue CAPACITY = B.comment("Maximum resource items inside one physical cargo container.").defineInRange("containerCapacity", 256, 1, 65536);
    public static final ModConfigSpec.DoubleValue SPEED = B.defineInRange("referenceBlocksPerSecond", 6, .1, 1000);
    public static final ModConfigSpec.IntValue FIXED = B.defineInRange("referenceHandlingSeconds", 30, 1, 3600);
    public static final ModConfigSpec.IntValue ACTIVE = B.comment("Per-plant concurrent containers. Stock is shared; adding players never adds production.").defineInRange("maximumActiveContainersPerPlant", 8, 1, 64);
    public static final ModConfigSpec.IntValue CAPTURE = B.defineInRange("captureSeconds", 120, 10, 1800);
    public static final ModConfigSpec.IntValue NOTICE = B.comment("Owned plants require this many minutes' notice and the defender's chosen 20:00 or 21:00 JST battle hour.").defineInRange("attackNoticeMinutes", 60, 1, 1440);
    public static final ModConfigSpec.IntValue COOLDOWN = B.defineInRange("recaptureCooldownMinutes", 60, 1, 1440);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> MATERIALS = B.comment("material=item resource keys; first matching exclusive material in the terrain region wins, then a region-gated common resource. Missing items are skipped.")
            .defineListAllowEmpty("resources", List.of("diamond=minecraft:diamond", "emerald=minecraft:emerald", "gold=minecraft:raw_gold", "uranium=mekanism:raw_uranium", "iron=minecraft:raw_iron", "copper=minecraft:raw_copper", "coal=minecraft:coal", "zinc=create:raw_zinc"), o -> o instanceof String s && s.length()<160 && s.contains("="));
    public static final ModConfigSpec SPEC = B.build();
    private PlantConfig() { }
}
