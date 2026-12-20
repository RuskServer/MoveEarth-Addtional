package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment;
import com.tacz.guns.api.item.nbt.AmmoItemDataAccessor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AmmoItemDataAccessor.class, remap = false)
interface FieldAmmoFilterMixin {
    @ModifyReturnValue(method = "isAmmoOfGun", at = @At("RETURN"))
    private boolean moveearth$grade(boolean matches, ItemStack gun, ItemStack ammo) {
        return matches && FieldEquipment.ap(gun) == FieldEquipment.ap(ammo);
    }
}
