package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.compat.tacz.FieldAmmo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class FieldStorageMixin {
    // Covers both ordinary placement and quick-move, including menus that bypass Slot.set.
    @Inject(method = "clicked", at = @At("RETURN"))
    private void moveearth$expireSupply(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer)) return;
        var menu = (AbstractContainerMenu)(Object)this;
        for (var dest : menu.slots) {
            if (dest.container == player.getInventory() || !dest.hasItem()) continue;
            var stack = dest.getItem();
            if (FieldAmmo.belongsTo(stack, player)) {
                FieldAmmo.strip(stack);
                dest.setChanged();
            }
        }
    }
}
