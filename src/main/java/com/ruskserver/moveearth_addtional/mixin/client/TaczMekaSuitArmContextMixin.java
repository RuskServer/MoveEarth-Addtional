package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.moveearth_addtional.client.compat.TaczArmRenderContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.tacz.guns.util.RenderHelper", remap = false)
public abstract class TaczMekaSuitArmContextMixin {
    // Both TaCZ overloads reach this implementation; select it explicitly to avoid signature ambiguity.
    @WrapMethod(method = "renderFirstPersonArm(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/client/renderer/MultiBufferSource;)V", remap = false)
    private static void moveearth$renderGunArm(LocalPlayer player, HumanoidArm arm, PoseStack pose,
                                               int light, MultiBufferSource buffers, Operation<Void> original) {
        TaczArmRenderContext.render(() -> original.call(player, arm, pose, light, buffers));
    }
}
