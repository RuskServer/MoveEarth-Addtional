package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.compat.tacz.*;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = AbstractGunItem.class, remap = false)
abstract class FieldReloadMixin {
    @Inject(method = "canReload", at = @At("RETURN"), cancellable = true)
    private void moveearth$stock(LivingEntity entity, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (!(entity instanceof Player p)) return;
        var gun = FieldAmmo.info(stack);
        if (gun == null) return;
        boolean available = gun.gun().getCurrentAmmoCount(stack) < gun.capacity() && FieldAmmo.draw(p, gun, 1, false) > 0;
        if (available || FieldEquipment.ap(stack)) result.setReturnValue(available);
    }

    @Inject(method = "unloadAmmo(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;ZI)I",
            at = @At("HEAD"), cancellable = true)
    private void moveearth$unload(ItemStack stack, LivingEntity entity, boolean chamber, int limit,
                                  CallbackInfoReturnable<Integer> result) {
        if (!(entity instanceof Player p) || p.level().isClientSide) return;
        if (FieldAmmo.foreign(stack, p)) FieldAmmo.strip(stack);
        if (!FieldEquipment.ap(stack) && FieldAmmo.issued(stack) == 0) return;
        var gun = FieldAmmo.info(stack);
        if (gun != null) result.setReturnValue(FieldAmmo.unload(p, gun, chamber, limit));
    }

    @Inject(method = "dropAllAmmo", at = @At("HEAD"), cancellable = true)
    private void moveearth$drop(Player player, ItemStack stack, CallbackInfo ci) {
        if (!FieldEquipment.ap(stack) && FieldAmmo.issued(stack) == 0) return;
        var gun = FieldAmmo.info(stack);
        if (gun == null) return;
        if (!player.level().isClientSide) {
            if (FieldAmmo.foreign(stack, player)) FieldAmmo.strip(stack);
            FieldAmmo.unload(player, gun, false, -1);
        }
        ci.cancel();
    }
}
