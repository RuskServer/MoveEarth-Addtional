package com.ruskserver.moveearth_addtional.network.c2s.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.dispatch.DispatchViewService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record C2S_RequestDispatchPacket(boolean openScreen) implements CustomPacketPayload {
    public static final Type<C2S_RequestDispatchPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "dispatch_request"));
    public static final StreamCodec<FriendlyByteBuf, C2S_RequestDispatchPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, value) -> buffer.writeBoolean(value.openScreen),
            buffer -> new C2S_RequestDispatchPacket(buffer.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer player)
            DispatchViewService.send(player, openScreen); });
    }
}
