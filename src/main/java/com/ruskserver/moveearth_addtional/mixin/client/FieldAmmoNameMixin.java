package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment;
import com.tacz.guns.item.AmmoItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AmmoItem.class, remap = false)
abstract class FieldAmmoNameMixin {
    @ModifyReturnValue(method = "getName", at = @At("RETURN"))
    private Component moveearth$grade(Component original, ItemStack stack) {
        if (!FieldEquipment.ap(stack)) return original;
        return Component.literal("AP ").withColor(0xff686e).append(original.copy().withColor(0xffffff));
    }
}
