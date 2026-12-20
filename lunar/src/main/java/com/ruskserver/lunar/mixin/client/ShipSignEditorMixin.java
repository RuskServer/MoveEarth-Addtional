package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipClientChunks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenSignEditorPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ShipSignEditorMixin {
    @Inject(method = "handleOpenSignEditor", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
        shift = At.Shift.AFTER), cancellable = true)
    private void waitForShipSign(ClientboundOpenSignEditorPacket packet, CallbackInfo callback) {
        var level = Minecraft.getInstance().level;
        if (level != null && ShipClientChunks.deferSignEditor(level, packet.getPos(), packet.isFrontText())) callback.cancel();
    }
}
