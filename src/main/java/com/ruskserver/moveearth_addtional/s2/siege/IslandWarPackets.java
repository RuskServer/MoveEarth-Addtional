package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.IslandWarScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public final class IslandWarPackets {
    private IslandWarPackets() {}

    public record Request(int id, IslandWarService.Action action, ResourceLocation dimension, ChunkPos chunk,
                          UUID reference, long price) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "island_war_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeVarInt(packet.id);
            buffer.writeEnum(packet.action);
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeChunkPos(packet.chunk);
            buffer.writeUUID(packet.reference);
            buffer.writeVarLong(packet.price);
        }, buffer -> new Request(buffer.readVarInt(), buffer.readEnum(IslandWarService.Action.class),
                buffer.readResourceLocation(), buffer.readChunkPos(), buffer.readUUID(), buffer.readVarLong()));

        @Override public Type<Request> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player && player.connection.hasChannel(View.TYPE)) {
                    PacketDistributor.sendToPlayer(player,
                            new View(id, IslandWarService.act(player, action, dimension, chunk, reference, price)));
                }
            });
        }
    }

    public record View(int id, CompoundTag data) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "island_war_view"));
        public static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.of((buf, value) -> {
            buf.writeVarInt(value.id);
            buf.writeNbt(value.data);
        }, buf -> new View(buf.readVarInt(), buf.readNbt()));

        @Override public Type<View> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> IslandWarScreen.receive(this));
        }
    }
}
