package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.scope.ScopePipCapturedLens;
import com.ruskserver.moveearth_addtional.client.scope.ScopePipRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.tacz.guns.client.renderer.scope.ScopeLensRenderer$Lens",remap=false)
public abstract class TaczCapturedLensMixin implements ScopePipCapturedLens {
    @Unique private long moveearth$pipFrame;
    @Inject(method="<init>",at=@At("TAIL"),remap=false)
    private void moveearth$tagPip(CallbackInfo callback) {
        moveearth$pipFrame=ScopePipRenderer.captureToken();
        ScopePipRenderer.captured(moveearth$pipFrame);
    }
    @Override public long moveearth$pipFrame(){return moveearth$pipFrame;}
}
