package com.ruskserver.moveearth_addtional.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.moveearth_addtional.client.flight.VoxelPlayerRig;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class VoxelPlayerItemMixin {
    @Inject(method="renderArmWithItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true)
    private void moveearth$displayItem(LivingEntity entity,ItemStack stack,ItemDisplayContext context,HumanoidArm arm,
                                       PoseStack pose,MultiBufferSource buffer,int light,CallbackInfo ci){
        if(stack.is(com.ruskserver.moveearth_addtional.item.ModItems.VOXEL_PROP.get())&&entity instanceof AbstractClientPlayer p&&((ItemInHandLayer<?,?>)(Object)this).getParentModel() instanceof PlayerModel<?> model
                &&VoxelPlayerRig.renderThird(p,model,stack,arm,pose,buffer,light))ci.cancel();
    }
}
