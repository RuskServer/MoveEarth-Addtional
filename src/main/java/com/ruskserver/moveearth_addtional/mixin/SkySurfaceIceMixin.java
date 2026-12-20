package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.terrain.SkyAmplifiedDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SurfaceSystem.class)
abstract class SkySurfaceIceMixin {
    @Unique private RandomState moveearth$randomState;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void moveearth$rememberRandomState(RandomState state, BlockState block, int seaLevel,
                                               PositionalRandomFactory random, CallbackInfo ci) {
        moveearth$randomState = state;
    }

    @Inject(method = "frozenOceanExtension", at = @At("HEAD"), cancellable = true)
    private void moveearth$skipSeaLevelIce(int minSurface, Biome biome, BlockColumn column,
        BlockPos.MutableBlockPos water, int x, int z, int height, CallbackInfo ci) {
        // This vanilla pass can turn air into packed ice at the global sea level.
        var density = moveearth$randomState.router().initialDensityWithoutJaggedness();
        while (density instanceof DensityFunctions.HolderHolder holder) density = holder.function().value();
        if (density instanceof SkyAmplifiedDensity) ci.cancel();
    }
}
