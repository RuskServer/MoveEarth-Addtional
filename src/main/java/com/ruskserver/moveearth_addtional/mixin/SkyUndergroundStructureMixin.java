package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
abstract class SkyUndergroundStructureMixin {
    @Inject(method = "generate", at = @At("HEAD"), cancellable = true)
    private void moveearth$skipUndergroundRuins(RegistryAccess registries, ChunkGenerator generator,
        BiomeSource biomes, RandomState state, StructureTemplateManager templates, long seed, ChunkPos chunk,
        int references, LevelHeightAccessor height, Predicate<Holder<Biome>> validBiome,
        CallbackInfoReturnable<StructureStart> ci) {
        if (!SkyIslandDensity.isAmplified(generator)) return;
        Structure structure = (Structure)(Object)this;
        var step = structure.step();
        if (structure.type() != StructureType.MINESHAFT &&
            (step == GenerationStep.Decoration.UNDERGROUND_STRUCTURES ||
                step == GenerationStep.Decoration.UNDERGROUND_DECORATION)) {
            ci.setReturnValue(StructureStart.INVALID_START);
        }
    }
}
