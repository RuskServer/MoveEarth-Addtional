package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.IcebergFeature;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IcebergFeature.class)
abstract class SkyIcebergMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void moveearth$skipSeaLevelIceberg(FeaturePlaceContext<BlockStateConfiguration> context,
                                                CallbackInfoReturnable<Boolean> ci) {
        // Vanilla fixes the entire feature to global sea level, where a sky world has open air.
        if (SkyIslandDensity.isAmplified(context.chunkGenerator())) ci.setReturnValue(false);
    }
}
