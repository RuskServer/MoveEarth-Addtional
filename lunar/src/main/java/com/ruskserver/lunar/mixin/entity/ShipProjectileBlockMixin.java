package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipProjectileCollision;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Projectile.class)
abstract class ShipProjectileBlockMixin {
    @ModifyArg(method = "onHitBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;onProjectileHit(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/entity/projectile/Projectile;)V"),
        index = 2)
    private BlockHitResult sendBackingCoordinates(BlockHitResult hit) {
        return ShipProjectileCollision.blockCallback(hit);
    }
}
