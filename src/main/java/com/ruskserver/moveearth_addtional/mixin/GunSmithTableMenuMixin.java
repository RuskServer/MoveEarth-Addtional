package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.jobs.GunSmithJobService;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Attributes one successful craft, before TaCZ splits its output into multiple item entities. */
@Mixin(targets = "com.tacz.guns.inventory.GunSmithTableMenu", remap = false)
public abstract class GunSmithTableMenuMixin {
    @Inject(method = "lambda$doCraft$4", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/crafting/GunSmithTableRecipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;", shift = At.Shift.AFTER), remap = false)
    private void moveearth$onCraft(net.minecraft.world.entity.player.Player player, GunSmithTableRecipe recipe,
                                   net.neoforged.neoforge.items.IItemHandler inventory, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        ItemStack result = recipe.getResultItem(serverPlayer.registryAccess());
        GunSmithJobService.awardCraft(serverPlayer, result);
    }
}
