package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the density function type.
 *
 * <p>{@code DENSITY_FUNCTION_TYPE} is not one of the registries NeoForge syncs
 * to clients, so this can live in a server-only build without the client ever
 * being asked to resolve it.
 */
public final class TerrainRegistration {
    public static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
            DeferredRegister.create(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Moveearth_addtional.MODID);

    static {
        DENSITY_FUNCTION_TYPES.register("sky_clearings", () -> SkyPlantSites.MAP_CODEC);
        DENSITY_FUNCTION_TYPES.register("sky_relief", () -> SkyIslandDensity.RELIEF_CODEC);
        DENSITY_FUNCTION_TYPES.register("sky_landform", () -> SkyLandform.MAP_CODEC);
        DENSITY_FUNCTION_TYPES.register("sky_sculpted", () -> SkyIslandDensity.SCULPTED_CODEC);
        DENSITY_FUNCTION_TYPES.register("sky_density", () -> SkyIslandDensity.MAP_CODEC);
    }

    private static final DeferredRegister<MapCodec<? extends SurfaceRules.RuleSource>> MATERIAL_RULES =
        DeferredRegister.create(BuiltInRegistries.MATERIAL_RULE, Moveearth_addtional.MODID);

    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
        DeferredRegister.create(BuiltInRegistries.BIOME_SOURCE, Moveearth_addtional.MODID);

    static {
        BIOME_SOURCES.register("sky_facility_biomes", () -> SkyFacilityBiomes.MAP_CODEC);
        DENSITY_FUNCTION_TYPES.register("sky_amplified", () -> SkyAmplifiedDensity.MAP_CODEC);
        DENSITY_FUNCTION_TYPES.register("sky_basin_climate", () -> SkyIslandClimate.MAP_CODEC);
        MATERIAL_RULES.register("sky_vanilla_surface", () -> SkyVanillaSurface.MAP_CODEC);
    }

    private TerrainRegistration() { }

    public static void register(IEventBus modEventBus) {
        DENSITY_FUNCTION_TYPES.register(modEventBus);
        MATERIAL_RULES.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
    }
}
