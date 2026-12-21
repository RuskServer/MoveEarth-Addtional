package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record AirScore(Phase phase, int ticks, int seconds, int red, int blue, boolean onRed,
                       boolean watching, int outside) implements CustomPacketPayload {
    public enum Phase { LAUNCH, LIVE, FINISH, CLEAR }
    public static final int HOLD = 40, SHOW = 160;
    static final Type<AirScore> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "air_score"));
    static final StreamCodec<FriendlyByteBuf, AirScore> CODEC = StreamCodec.of((b,p) -> {
        b.writeEnum(p.phase);
        b.writeVarInt(p.ticks);
        b.writeVarInt(p.seconds);
        b.writeByte(p.red);
        b.writeByte(p.blue);
        b.writeBoolean(p.onRed);
        b.writeBoolean(p.watching);
        b.writeByte(p.outside);
    }, b -> new AirScore(b.readEnum(Phase.class), b.readVarInt(), b.readVarInt(), b.readUnsignedByte(),
            b.readUnsignedByte(), b.readBoolean(), b.readBoolean(), b.readUnsignedByte()));

    @Override public Type<AirScore> type() { return TYPE; }

    static void register(PayloadRegistrar registrar) {
        registrar.versioned("air-score-v1").optional().playToClient(TYPE, CODEC, (packet, ctx) ->
                ctx.enqueueWork(() -> com.ruskserver.moveearth_addtional.client.flight.AirScoreHud.receive(packet)));
    }
}
