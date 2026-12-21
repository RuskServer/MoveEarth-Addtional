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

@Mixin(value = ServerGamePacketListenerImpl.class, priority = 900)
abstract class ShipFloatingMixin implements ShipMotion.CarryBaseline {
    @Shadow private double firstGoodX, firstGoodY, firstGoodZ;
    @Shadow private double lastGoodX, lastGoodY, lastGoodZ;
    @Shadow private net.minecraft.world.phys.Vec3 awaitingPositionFromClient;

    @Override public void lunar$carried(net.minecraft.world.phys.Vec3 delta) {
        if (awaitingPositionFromClient != null) return;
        firstGoodX += delta.x; firstGoodY += delta.y; firstGoodZ += delta.z;
        lastGoodX += delta.x; lastGoodY += delta.y; lastGoodZ += delta.z;
    }

    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "handleMovePlayer", at = @At("HEAD"), argsOnly = true)
    private net.minecraft.network.protocol.game.ServerboundMovePlayerPacket lunar$alignFeet(
            net.minecraft.network.protocol.game.ServerboundMovePlayerPacket packet) {
        return com.ruskserver.lunar.ship.ShipWalkServer.rebase(player, packet, awaitingPositionFromClient != null);
    }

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
