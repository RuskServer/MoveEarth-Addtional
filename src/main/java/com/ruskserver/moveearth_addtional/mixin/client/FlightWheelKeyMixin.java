package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.flight.FlightWheel;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class FlightWheelKeyMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void moveearth$pilotKey(long window, int key, int scan, int action, int mods, CallbackInfo ci) {
        if (FlightWheel.consume(window, key, scan, action)) ci.cancel();
    }
}
