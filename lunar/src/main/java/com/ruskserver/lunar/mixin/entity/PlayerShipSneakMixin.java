package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerShipSneakMixin {
    @Inject(method = "canFallAtLeast", at = @At("RETURN"), cancellable = true)
    private void recognizeShipSupport(double x, double z, float distance, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() && ShipMotion.hasSupportAt((Player) (Object) this, x, z, distance)) {
            result.setReturnValue(false);
        }
    }
    @Inject(method = "canPlayerFitWithinBlocksAndEntitiesWhen", at = @At("RETURN"), cancellable = true)
    private void fitInsideShip(net.minecraft.world.entity.Pose pose, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() && !ShipMotion.canEnterPose((Player) (Object) this, pose)) {
            result.setReturnValue(false);
        }
    }
}
