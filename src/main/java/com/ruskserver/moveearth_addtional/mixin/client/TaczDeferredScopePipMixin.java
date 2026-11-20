package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.ruskserver.moveearth_addtional.client.scope.ScopePipCapturedLens;
import com.ruskserver.moveearth_addtional.client.scope.ScopePipRenderer;
import com.ruskserver.moveearth_addtional.client.scope.ScopeShadowRenderer;
import com.tacz.guns.config.client.RenderConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="com.tacz.guns.client.renderer.scope.ScopeLensRenderer",remap=false)
public abstract class TaczDeferredScopePipMixin {
    // Capture remains available for PIP when TaCZ's cosmetic lens effects are switched off.
    @ModifyExpressionValue(method="capture",at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;get()Ljava/lang/Object;"),remap=false)
    private static Object moveearth$enablePipCapture(Object enabled){
        return Boolean.TRUE.equals(enabled)||ScopePipRenderer.capturingPip();
    }
    // The second read gates drawLens; the first read gates optional contour preparation.
    @ModifyExpressionValue(method="render",at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;get()Ljava/lang/Object;",ordinal=1),remap=false)
    private static Object moveearth$drawCapturedPip(Object enabled){
        return Boolean.TRUE.equals(enabled)||ScopePipRenderer.hasCapturedPip();
    }
    @WrapOperation(method="render",at=@At(value="INVOKE",
            target="Lcom/tacz/guns/client/renderer/scope/ScopeLensRenderer;drawLens(Lcom/tacz/guns/client/renderer/scope/ScopeLensRenderer$Lens;IILcom/tacz/guns/client/renderer/scope/ScopeLensContour$Lookup;)V"),remap=false)
    private static void moveearth$compositePip(@Coerce Object captured,int width,int height,@Coerce Object contour,Operation<Void> original){
        boolean selected=captured instanceof ScopePipCapturedLens lens && ScopePipRenderer.currentCapture(lens.moveearth$pipFrame());
        if(selected)ScopePipRenderer.compositeCaptured();
        // Do not turn cosmetic effects on for other lenses merely because this frame contains PIP.
        if(RenderConfig.EXPERIMENTAL_SCOPE_LENS.get())original.call(captured,width,height,contour);
    }
    @Inject(method="render",at=@At("RETURN"),remap=false)
    private static void moveearth$finishScope(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback){
        if(ScopePipRenderer.hasCapturedPip())ScopeShadowRenderer.flushDeferred();
    }

}
