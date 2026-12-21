package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class PlayerShipCollisionMixin {
    @Inject(method = {"getEyePosition()Lnet/minecraft/world/phys/Vec3;", "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"},
            at = @At("RETURN"), cancellable = true)
    private void lunar$eyeOnShip(CallbackInfoReturnable<Vec3> result) {
        if ((Object) this instanceof Player player) {
            Vec3 shift = ShipMotion.eyeOffset(player);
            if (shift != Vec3.ZERO) result.setReturnValue(result.getReturnValue().add(shift));
        }
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void lunar$turn(double horizontal, double vertical, CallbackInfo callback) {
        if ((Object) this instanceof Player player && ShipMotion.turnOnDeck(player, horizontal, vertical))
            callback.cancel();
    }

    @Inject(method = "move", at = @At("HEAD"))
    private void lunar$beginMove(MoverType type, Vec3 movement, CallbackInfo callback) {
        if ((Object) this instanceof Player player) ShipMotion.beginMovement(player, type == MoverType.SELF);
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void inheritShipMomentum(MoverType type, Vec3 movement, CallbackInfo callback) {
        if ((Object) this instanceof Player player) ShipMotion.finishMovement(player);
    }

    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void resolveShipCollision(Vec3 motion, CallbackInfoReturnable<Vec3> result) {
        Vec3 resolved = result.getReturnValue();
        Vec3 changed = ShipMotion.collide((Entity) (Object) this, motion, resolved);
        if (changed != resolved) result.setReturnValue(changed);
    }
}
