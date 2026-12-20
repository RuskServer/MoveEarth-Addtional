package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class BulkMenuMixin {
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void moveearth$checkHotbarDestination(int index, int button, ClickType type, Player player, CallbackInfo ci) {
        if (type != ClickType.SWAP || (button < 0 || button >= 9) && button != 40) return;
        var menu = (AbstractContainerMenu)(Object)this;
        if (index < 0 || index >= menu.slots.size()) return;
        var slot = menu.getSlot(index);
        if (!BulkInventory.canSwap(slot.container, slot.getContainerSlot(), player.getInventory(), button)) ci.cancel();
    }
}
