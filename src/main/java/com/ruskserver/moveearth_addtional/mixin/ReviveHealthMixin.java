package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.s2.combat.SuppressionService;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "team.creative.playerrevive.server.PlayerReviveServer", remap = false)
abstract class ReviveHealthMixin {
    // Only a successful revive uses this path. Custody and logout reset the capability directly.
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "revive",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private static void moveearth$recover(Player player, float configured,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
        original.call(player, player.getMaxHealth());
        if (player instanceof net.minecraft.server.level.ServerPlayer target) SuppressionService.reset(target);
    }
}
