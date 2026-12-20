package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.inventory.AmmoWheel;
import com.tacz.guns.client.input.ReloadKey;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ReloadKey.class, remap = false)
abstract class FieldReloadKeyMixin {
    @Inject(method = "onReloadPress", at = @At("HEAD"), cancellable = true)
    private static void moveearth$press(CallbackInfoReturnable<Boolean> result) {
        if (AmmoWheel.press()) result.setReturnValue(true);
    }

    @Inject(method = "autoReload", at = @At("HEAD"), cancellable = true)
    private static void moveearth$hold(PlayerTickEvent.Pre event, CallbackInfo ci) {
        if (AmmoWheel.pending()) ci.cancel();
    }
}
