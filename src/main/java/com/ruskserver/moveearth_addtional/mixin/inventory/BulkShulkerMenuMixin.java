package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShulkerBoxMenu.class)
abstract class BulkShulkerMenuMixin {
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V", at = @At("RETURN"))
    private void moveearth$markMirroredStorage(int id, Inventory player, Container storage, CallbackInfo ci) {
        if (player.player.level().isClientSide) BulkInventory.markClientChest(storage);
    }
}
