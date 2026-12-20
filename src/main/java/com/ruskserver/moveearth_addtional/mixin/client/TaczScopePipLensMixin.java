package com.ruskserver.moveearth_addtional.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.moveearth_addtional.client.scope.ScopePipRenderer;
import com.ruskserver.moveearth_addtional.client.scope.ScopeShadowRenderer;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Pseudo
@Mixin(targets = "com.tacz.guns.client.model.BedrockAttachmentModel", remap = false)
public abstract class TaczScopePipLensMixin {
    @Shadow(remap = false) private ItemStack attachmentItem;
    @Shadow(remap = false) private ItemStack currentGunItem;
    @Shadow(remap = false) protected List<Boolean> isScopeOcular;
    @Shadow(remap = false) protected List<List<BedrockPart>> ocularNodePaths;
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderOcularAndDivision",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/client/renderer/scope/ScopeLensRenderer;capture(FFFILcom/tacz/guns/client/resource/pojo/display/attachment/ScopeLensConfig;Ljava/util/function/Consumer;Ljava/util/function/Consumer;)Z"), remap = false)
    private boolean moveearth$captureLens(float x, float y, float radius, int stencil,
            com.tacz.guns.client.resource.pojo.display.attachment.ScopeLensConfig config,
            java.util.function.Consumer<com.mojang.blaze3d.vertex.VertexConsumer> ocular,
            java.util.function.Consumer<MultiBufferSource> reticle,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original,
            PoseStack pose, ItemDisplayContext context, RenderType type, int light, int overlay,
            boolean selective, MultiBufferSource buffers) {
        if (!context.firstPerson()) return original.call(x, y, radius, stencil, config, ocular, reticle);
        long previous = ScopePipRenderer.beginCapture(currentGunItem, attachmentItem, isScopeOcular, stencil, selective);
        try { return original.call(x, y, radius, stencil, config, ocular, reticle); }
        finally { ScopePipRenderer.endCapture(previous); }
    }

    /** After TaCZ has stencilled the eyepieces: shade them with the scope shadow. */
    @Inject(method = "renderOcularAndDivision", at = @At("TAIL"), remap = false)
    private void moveearth$drawScopeShadow(PoseStack pose, ItemDisplayContext context, RenderType type,
                                          int light, int overlay, boolean selective, MultiBufferSource buffers, CallbackInfo callback) {
        if (context.firstPerson()) ScopeShadowRenderer.render(pose, ocularNodePaths, isScopeOcular, currentGunItem);
    }
}
