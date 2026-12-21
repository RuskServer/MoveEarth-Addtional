package com.ruskserver.lunar.network;

import com.ruskserver.lunar.LunarMod;
import com.ruskserver.lunar.client.ShipWalkClient;
import com.ruskserver.lunar.ship.ShipWalkServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class WalkPackets {
    private WalkPackets() {}

    // Sent immediately before the vanilla position packet. No client-supplied displacement.
    public record Frame(int generation, long tick) implements CustomPacketPayload {
        public static final Type<Frame> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "walk_frame"));
        static final StreamCodec<FriendlyByteBuf, Frame> CODEC = StreamCodec.of(
                (b, p) -> b.writeVarInt(p.generation).writeVarLong(p.tick), b -> new Frame(b.readVarInt(), b.readVarLong()));
        @Override public Type<Frame> type() { return TYPE; }
    }

    public record Feet(int player, int slot, int generation, Vec3 local) implements CustomPacketPayload {
        public static final Type<Feet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "walk_feet"));
        static final StreamCodec<FriendlyByteBuf, Feet> CODEC = StreamCodec.of(
                (b, p) -> b.writeVarInt(p.player).writeVarInt(p.slot).writeVarInt(p.generation).writeVec3(p.local),
                b -> new Feet(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVec3()));
        @Override public Type<Feet> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("walk-1").optional()
                .playToServer(Frame.TYPE, Frame.CODEC, (p, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) ShipWalkServer.receive(player, p);
                })
                .playToClient(Feet.TYPE, Feet.CODEC, (p, ctx) -> ShipWalkClient.receive(p));
    }
}
