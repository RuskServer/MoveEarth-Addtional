package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Override the effective value on every read, including after CreativeCore config reloads. */
@Pseudo
@Mixin(targets = "team.creative.playerrevive.server.ReviveEventServer", remap = false)
abstract class ReviveProtectionMixin {
    @ModifyExpressionValue(method = "playerDamage", at = @At(value = "FIELD",
            target = "Lteam/creative/playerrevive/PlayerReviveConfig$Bleeding;disablePlayerDamage:Z"))
    private boolean moveearth$protectDownedPlayers(boolean configured) {
        return true;
    }
}
