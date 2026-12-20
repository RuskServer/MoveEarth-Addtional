package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Item.class)
abstract class SkillMiningMixin {
    @WrapOperation(method="mineBlock",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"),require=0)
    private void moveearth$wear(ItemStack stack,int damage,LivingEntity entity,EquipmentSlot slot,Operation<Void> original,
                                ItemStack tool,Level level,BlockState state,BlockPos pos,LivingEntity miner) {
        if(miner instanceof ServerPlayer p) {
            if(stack.is(ItemTags.AXES) && state.is(BlockTags.LOGS) && SkillEffects.roll(p,20)) return;
            if(stack.is(ItemTags.PICKAXES) && SkillEffects.natural(p,pos,state) && SkillEffects.roll(p,1)) return;
        }
        original.call(stack,damage,entity,slot);
    }
}
