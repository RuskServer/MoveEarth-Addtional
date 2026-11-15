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
    @Inject(method = "renderOcularAndDivision", at = @At("HEAD"), remap = false)
    private void moveearth$drawLens(PoseStack pose, ItemDisplayContext context, RenderType type,
                                   int light, int overlay, boolean selective, MultiBufferSource buffers, CallbackInfo callback) {
        if (context.firstPerson()) ScopePipRenderer.composite(currentGunItem, attachmentItem, isScopeOcular, selective);
    }

    /** After TaCZ has stencilled the eyepieces: shade them with the scope shadow. */
    @Inject(method = "renderOcularAndDivision", at = @At("TAIL"), remap = false)
    private void moveearth$drawScopeShadow(PoseStack pose, ItemDisplayContext context, RenderType type,
                                          int light, int overlay, boolean selective, MultiBufferSource buffers, CallbackInfo callback) {
        if (context.firstPerson()) ScopeShadowRenderer.render(pose, ocularNodePaths, isScopeOcular, currentGunItem);
    }
}
