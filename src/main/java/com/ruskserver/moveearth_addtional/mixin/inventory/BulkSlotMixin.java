package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
abstract class BulkSlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void moveearth$checkFootprint(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!BulkInventory.canPlace((Slot)(Object)this, stack)) cir.setReturnValue(false);
    }
}
