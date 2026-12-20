package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ShipFloatingMixin {
    @Inject(method = "noBlocksAround", at = @At("HEAD"), cancellable = true)
    private void recognizeShipAsGround(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof Player player && ShipMotion.supported(player)) result.setReturnValue(false);
    }
    @Shadow public net.minecraft.server.level.ServerPlayer player;

    @Inject(method = "isPlayerCollidingWithAnythingNew", at = @At("RETURN"), cancellable = true)
    private void recognizeNewShipOverlap(LevelReader level, AABB before, double x, double y, double z,
                                         CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() && ShipMotion.crossesHull(player, before, x, y, z)) {
            result.setReturnValue(true);
        }
    }
}
