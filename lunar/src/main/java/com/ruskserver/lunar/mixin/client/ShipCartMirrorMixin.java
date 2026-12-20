package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipVehiclesClient;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractMinecart.class)
abstract class ShipCartMirrorMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void useServerCartPositions(CallbackInfo callback) {
        if (ShipVehiclesClient.isMirror((AbstractMinecart) (Object) this)) callback.cancel();
    }
}
