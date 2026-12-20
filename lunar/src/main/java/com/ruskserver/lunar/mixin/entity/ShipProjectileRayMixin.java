package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipProjectileCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Predicate;

@Mixin(ProjectileUtil.class)
abstract class ShipProjectileRayMixin {
    @Redirect(method = "getHitResult", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private static BlockHitResult clipShips(Level level, ClipContext ctx, Vec3 start, Entity entity,
                                           Predicate<Entity> filter, Vec3 delta, Level world, float padding, ClipContext.Block mode) {
        return ShipProjectileCollision.clip(level, ctx, entity);
    }
}
