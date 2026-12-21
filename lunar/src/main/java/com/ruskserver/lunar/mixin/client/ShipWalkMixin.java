package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipWalkClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class ShipWalkMixin {
    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void lunar$walkFrame(CallbackInfo ci) {
        ShipWalkClient.send((LocalPlayer)(Object)this);
    }
}
