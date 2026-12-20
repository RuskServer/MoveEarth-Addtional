package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class BulkHotbarPacketMixin {
    @Shadow public ServerPlayer player;

    @ModifyExpressionValue(method = "handleSetCarriedItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundSetCarriedItemPacket;getSlot()I"))
    private int moveearth$selectRealCannonSlot(int selected) {
        return BulkInventory.hotbarAnchor(player.getInventory(), selected);
    }
}
