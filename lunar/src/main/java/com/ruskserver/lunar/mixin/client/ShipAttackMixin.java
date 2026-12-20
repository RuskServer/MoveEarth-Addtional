package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipClientChunks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ShipAttackMixin {
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void continueMiningShip(boolean attacking, CallbackInfo callback) {
        var game = (Minecraft) (Object) this;
        if (ShipClientChunks.suppressVanillaMining(game, attacking)) callback.cancel();
    }
}
