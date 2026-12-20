package com.ruskserver.lunar.mixin.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.lunar.ship.ShipMotion;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ShipSleepMixin {
    @WrapOperation(method = "startSleeping", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;setPosToBed(Lnet/minecraft/core/BlockPos;)V"))
    private void positionOnShipBed(LivingEntity entity, BlockPos bed, Operation<Void> original) {
        Vec3 stored = Vec3.atBottomCenterOf(bed).add(0, .6875, 0);
        Vec3 visible = entity instanceof Player ? ShipMotion.projectBacking(entity.level(), stored) : null;
        if (visible == null) original.call(entity, bed);
        else entity.setPos(visible.x, visible.y, visible.z);
    }

    @Inject(method = "lambda$stopSleeping$12", at = @At("TAIL"))
    private void wakeOnShip(BlockPos bed, CallbackInfo callback) {
        var entity = (LivingEntity) (Object) this;
        if (!(entity instanceof Player) || ShipMotion.projectBacking(entity.level(), Vec3.atBottomCenterOf(bed)) == null) return;
        Vec3 visible = ShipMotion.projectBacking(entity.level(), entity.position());
        if (visible == null) return;
        entity.setPos(visible.x, visible.y, visible.z);
        if (entity.level() instanceof ServerLevel level) {
            entity.setYRot(ShipyardCircuit.projectYaw(level, bed, entity.getYRot()));
        }
    }

    @Inject(method = "getBedOrientation", at = @At("RETURN"), cancellable = true)
    private void shipBedOrientation(CallbackInfoReturnable<Direction> result) {
        var entity = (LivingEntity) (Object) this;
        entity.getSleepingPos().ifPresent(pos -> {
            Direction direction = ShipMotion.bedDirection(entity, pos);
            if (direction != null) result.setReturnValue(direction);
        });
    }
}
