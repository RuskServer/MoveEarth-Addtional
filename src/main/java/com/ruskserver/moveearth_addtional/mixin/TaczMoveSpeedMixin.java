package com.ruskserver.moveearth_addtional.mixin;

import com.tacz.guns.resource.pojo.data.gun.MoveSpeed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** TaCZ 1.2.0 clamps negative movement bonuses to zero only when an attachment is evaluated. */
@Mixin(value = MoveSpeed.class, remap = false)
public abstract class TaczMoveSpeedMixin {
    @Inject(method = "of", at = @At("HEAD"), cancellable = true, remap = false)
    private static void moveearth$keepMovementPenalties(MoveSpeed base, List<MoveSpeed> modifiers,
                                                        CallbackInfoReturnable<MoveSpeed> cir) {
        float normal = base.getBaseMultiplier();
        float aim = base.getAimMultiplier();
        float reload = base.getReloadMultiplier();
        for (MoveSpeed modifier : modifiers) {
            normal += modifier.getBaseMultiplier();
            aim += modifier.getAimMultiplier();
            reload += modifier.getReloadMultiplier();
        }
        // Attribute ADD_MULTIPLIED_TOTAL uses 1 + amount; -1 would immobilize the shooter.
        cir.setReturnValue(new MoveSpeed(Math.max(-0.85F, normal), Math.max(-0.85F, aim), Math.max(-0.85F, reload)));
    }
}
