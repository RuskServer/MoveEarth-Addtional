package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipProjectileCollision;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractArrow.class)
abstract class ShipArrowMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult clipShips(Level level, ClipContext ctx) {
        return ShipProjectileCollision.clip(level, ctx, (AbstractArrow) (Object) this);
    }

    @Inject(method = "onHitBlock", at = @At("RETURN"))
    private void anchorToShip(BlockHitResult hit, CallbackInfo callback) {
        ShipProjectileCollision.attach((AbstractArrow) (Object) this, hit);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void moveAnchoredArrow(CallbackInfo callback) {
        ShipProjectileCollision.follow((AbstractArrow) (Object) this);
    }

    @Inject(method = "shouldFall", at = @At("HEAD"), cancellable = true)
    private void keepArrowInShip(CallbackInfoReturnable<Boolean> callback) {
        if (ShipProjectileCollision.attached((AbstractArrow) (Object) this)) callback.setReturnValue(false);
    }
}
