package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.inventory.AmmoWheel;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class FieldWheelMouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void moveearth$wheel(double elapsed, CallbackInfo ci) {
        if (com.ruskserver.moveearth_addtional.client.flight.FlightWheel.move(accumulatedDX, accumulatedDY)) {
            accumulatedDX = accumulatedDY = 0;
            return;
        }
        if (AmmoWheel.move(accumulatedDX)) accumulatedDX = accumulatedDY = 0;
    }
}
