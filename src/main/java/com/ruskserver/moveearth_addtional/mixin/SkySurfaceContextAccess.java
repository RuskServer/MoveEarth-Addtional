package com.ruskserver.moveearth_addtional.mixin;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$Context")
public interface SkySurfaceContextAccess {
    @Accessor("biomeGetter") Function<BlockPos, Holder<Biome>> moveearth$biomes();
    @Accessor("stoneDepthAbove") int moveearth$depth();
    @Accessor("waterHeight") int moveearth$water();
}
