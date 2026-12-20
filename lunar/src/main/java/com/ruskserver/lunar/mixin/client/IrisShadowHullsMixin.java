package com.ruskserver.lunar.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.lunar.client.ShipClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
abstract class IrisShadowHullsMixin {
    @Shadow public static Frustum FRUSTUM;
    @Shadow public static Matrix4f MODELVIEW;
    @Shadow @Final private RenderBuffers buffers;
    @Shadow @Final private boolean shouldRenderTerrain;

    @Inject(method = "renderShadows", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/RenderBuffers;bufferSource()Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;",
        shift = At.Shift.AFTER), require = 0)
    private void lunar$drawHulls(@Coerce Object renderer, Camera camera, CallbackInfo callback) {
        if (!shouldRenderTerrain) return;
        var stack = new PoseStack();
        stack.mulPose(MODELVIEW);
        ShipClient.drawShadowHulls(camera, FRUSTUM, stack, buffers.bufferSource());
    }
}
