package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.s2.combat.SuppressionService;
import com.ruskserver.moveearth_addtional.s2.combat.DeathEquipment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class DeathEquipmentMixin {
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void moveearth$beforeDrops(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            DeathEquipment.reserve(player);
            if (!com.ruskserver.moveearth_addtional.pvp.PvpMatchManager.INSTANCE.isActive(player))
                SuppressionService.finish(player, player.getKillCredit() instanceof ServerPlayer source ? source : null);
            if (!player.isCreative() && !com.ruskserver.moveearth_addtional.pvp.PvpMatchManager.INSTANCE.isActive(player)
                    && player.getKillCredit() instanceof ServerPlayer killer) {
                com.ruskserver.moveearth_addtional.s2.governance.PactService.death(player,killer);
                com.ruskserver.moveearth_addtional.compat.tacz.FieldResupply.reward(killer, player.getUUID());
            }
        }
    }
}
