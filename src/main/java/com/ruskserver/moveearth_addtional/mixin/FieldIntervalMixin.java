package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GunData.class, remap = false)
abstract class FieldIntervalMixin {
    @ModifyReturnValue(method = "getShootInterval", at = @At("RETURN"))
    private long moveearth$interval(long value, LivingEntity shooter, FireMode mode, ItemStack stack) {
        return shooter instanceof Player && stack != null ? FieldEquipment.condition(stack).interval(value) : value;
    }
}
