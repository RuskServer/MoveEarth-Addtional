package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BundleContents.Mutable.class)
abstract class BulkBundleMixin {
    @Inject(method = "tryInsert", at = @At("HEAD"), cancellable = true)
    private void moveearth$blockPackedCargo(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (BulkInventory.size(stack) != BulkInventory.SINGLE) cir.setReturnValue(0);
    }

    @Inject(method = "tryTransfer", at = @At("HEAD"), cancellable = true)
    private void moveearth$checkCargoBeforeRemoving(Slot slot, Player player, CallbackInfoReturnable<Integer> cir) {
        if (BulkInventory.size(slot.getItem()) != BulkInventory.SINGLE) cir.setReturnValue(0);
    }
}
