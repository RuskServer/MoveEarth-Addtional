package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.client.Camera;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class ShipCameraFluidMixin {
    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void renderShipFluidFog(CallbackInfoReturnable<FogType> result) {
        if (result.getReturnValue() != FogType.NONE) return;
        var fluid = ShipMotion.clientFluidAt(((Camera) (Object) this).getPosition());
        if (fluid.is(FluidTags.WATER)) result.setReturnValue(FogType.WATER);
        else if (fluid.is(FluidTags.LAVA)) result.setReturnValue(FogType.LAVA);
    }
}
