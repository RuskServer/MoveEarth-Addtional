package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipInteraction;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class ShipBlockUpdateMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
        at = @At("HEAD"), cancellable = true)
    private void skipBackingCoordinates(Packet<?> packet, PacketSendListener completion, CallbackInfo callback) {
        if (packet instanceof ClientboundBlockUpdatePacket update
            && ShipInteraction.isBackingUpdate((ServerCommonPacketListenerImpl) (Object) this, update)) callback.cancel();
    }
}
