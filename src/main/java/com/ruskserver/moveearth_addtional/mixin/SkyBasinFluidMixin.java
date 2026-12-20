package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.terrain.SkyIslandBasins;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class SkyBasinFluidMixin {
    @Shadow @Final private Holder<NoiseGeneratorSettings> settings;
    @Shadow @Final @Mutable private Supplier<Aquifer.FluidPicker> globalFluidPicker;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void moveearth$useBasinFluids(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings, CallbackInfo ci) {
        if (settings.is(SkyIslandDensity.AMPLIFIED_SETTINGS)) {
            globalFluidPicker = () -> SkyIslandBasins::fluid;
        }
    }

    @Inject(method = "applyCarvers", at = @At("HEAD"), cancellable = true)
    private void moveearth$useDensityCaves(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes,
                                           StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step,
                                           CallbackInfo ci) {
        // The density function protects the island shell and fluid basin walls.
        if (settings.is(SkyIslandDensity.AMPLIFIED_SETTINGS)) ci.cancel();
    }
}
