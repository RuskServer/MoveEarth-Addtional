package com.ruskserver.moveearth_addtional.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.ruskserver.moveearth_addtional.client.upscale.UpscaleRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(RenderTarget.class)
public abstract class UpscaleViewportMixin {
    @ModifyVariable(method = "bindWrite(Z)V", at = @At("HEAD"), argsOnly = true)
    private boolean moveearth$matchWorldOrOutlineViewport(boolean setViewport) {
        RenderTarget world = UpscaleRenderer.worldTargetOverride();
        if (setViewport || world == null) return setViewport;
        // Vanilla normally gives these targets identical dimensions and keeps the last viewport.
        RenderTarget target = (RenderTarget) (Object) this;
        return target == world || target == Minecraft.getInstance().levelRenderer.entityTarget();
    }
}
