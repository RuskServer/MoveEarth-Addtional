package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class BulkCreativePacketMixin {
    @Shadow public ServerPlayer player;

    @WrapOperation(method = "handleSetCreativeModeSlot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;setByPlayer(Lnet/minecraft/world/item/ItemStack;)V"))
    private void moveearth$protectCreativeImport(Slot slot, ItemStack stack, Operation<Void> original) {
        if (BulkInventory.canPlace(slot, stack)) original.call(slot, stack);
        else player.inventoryMenu.sendAllDataToRemote();
    }
}
