package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
abstract class BulkPlayerInventoryMixin {
    @Inject(method = "swapPaint", at = @At("HEAD"), cancellable = true)
    private void moveearth$scrollCannonAsOneItem(double delta, CallbackInfo ci) {
        var inventory = (Inventory)(Object)this;
        inventory.selected = BulkInventory.scrollHotbar(inventory, -(int)Math.signum(delta));
        ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void moveearth$keepSelectedCannonAnchor(CallbackInfo ci) {
        var inventory = (Inventory)(Object)this;
        inventory.selected = BulkInventory.hotbarAnchor(inventory, inventory.selected);
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void moveearth$firstUncoveredSlot(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(BulkInventory.findEmpty((Inventory)(Object)this, ItemStack.EMPTY));
    }

    @WrapOperation(method = {"addResource(Lnet/minecraft/world/item/ItemStack;)I",
            "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getFreeSlot()I"))
    private int moveearth$findShape(Inventory inventory, Operation<Integer> original, ItemStack stack) {
        return BulkInventory.size(stack) == BulkInventory.SINGLE ? original.call(inventory) : BulkInventory.findEmpty(inventory, stack);
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void moveearth$checkExplicitSlot(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (slot < 0 || stack.isEmpty()) return;
        var inventory = (Inventory)(Object)this;
        var existing = inventory.getItem(slot);
        if (!BulkInventory.canPlace(inventory, slot, stack)
                || !existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)
                && (BulkInventory.size(existing) != BulkInventory.SINGLE || BulkInventory.size(stack) != BulkInventory.SINGLE)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("RETURN"), cancellable = true)
    private void moveearth$checkMergeResult(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int slot = cir.getReturnValueI();
        if (slot >= 0 && !BulkInventory.canPlace((Inventory)(Object)this, slot, stack)) cir.setReturnValue(-1);
    }

    @Inject(method = "pickSlot", at = @At("HEAD"), cancellable = true)
    private void moveearth$validatePickSlot(int slot, CallbackInfo ci) {
        var inventory = (Inventory)(Object)this;
        if (!BulkInventory.canSwap(inventory, slot, inventory, inventory.getSuitableHotbarSlot())) ci.cancel();
    }

    @Inject(method = "setPickedItem", at = @At("HEAD"), cancellable = true)
    private void moveearth$validatePickedItem(ItemStack stack, CallbackInfo ci) {
        var inventory = (Inventory)(Object)this;
        if (inventory.findSlotMatchingItem(stack) >= 0) return;
        int target = inventory.getSuitableHotbarSlot();
        if (!BulkInventory.canPlace(inventory, target, stack)
                || BulkInventory.size(inventory.getItem(target)) != BulkInventory.SINGLE) ci.cancel();
    }
}
