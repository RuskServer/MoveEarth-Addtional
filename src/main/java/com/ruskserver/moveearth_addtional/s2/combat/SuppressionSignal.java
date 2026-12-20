package com.ruskserver.moveearth_addtional.s2.combat;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.SuppressionOverlay;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record SuppressionSignal(float strength) implements CustomPacketPayload {
    static final Type<SuppressionSignal> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "suppression"));
    static final StreamCodec<RegistryFriendlyByteBuf, SuppressionSignal> CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, SuppressionSignal::strength, SuppressionSignal::new);

    public static void register(PayloadRegistrar registrar) {
        registrar.optional().playToClient(TYPE, CODEC, (packet, context) ->
                context.enqueueWork(() -> SuppressionOverlay.receive(packet.strength)));
    }

    static void send(ServerPlayer player, float strength) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, new SuppressionSignal(strength));
    }
    @Override public Type<SuppressionSignal> type() { return TYPE; }
}
