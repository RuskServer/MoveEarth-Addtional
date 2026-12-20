package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HoeItem.class)
abstract class SkillHoeMixin {
    @WrapOperation(method="useOn",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"),require=0)
    private void moveearth$till(ItemStack stack,int damage,LivingEntity entity,EquipmentSlot slot,Operation<Void> original) {
        if(entity instanceof ServerPlayer p && SkillEffects.roll(p,14)) return;
        original.call(stack,damage,entity,slot);
    }
}
