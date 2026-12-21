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
import java.util.List;
import net.minecraft.core.BlockPos;
import com.ruskserver.moveearth_addtional.client.pvp.SiegeFlagRenderer;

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

    public record Flag(BlockPos pos, boolean attacker, boolean contested) {}

    public record Flags(UUID war, ResourceLocation dimension, boolean attacking, List<Flag> points)
            implements CustomPacketPayload {
        public static final Type<Flags> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "island_war_flags"));
        public static final StreamCodec<FriendlyByteBuf, Flags> CODEC = StreamCodec.of((buf, data) -> {
            buf.writeUUID(data.war);
            buf.writeResourceLocation(data.dimension);
            buf.writeBoolean(data.attacking);
            buf.writeCollection(data.points, (out, flag) -> {
                out.writeBlockPos(flag.pos);
                out.writeBoolean(flag.attacker);
                out.writeBoolean(flag.contested);
            });
        }, buf -> new Flags(buf.readUUID(), buf.readResourceLocation(), buf.readBoolean(),
                buf.readList(in -> new Flag(in.readBlockPos(), in.readBoolean(), in.readBoolean()))));

        @Override public Type<Flags> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> SiegeFlagRenderer.receive(this));
        }

        static void send(ServerPlayer player, UUID war, boolean attacking, List<Flag> points) {
            if (player.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(player, new Flags(war, player.level().dimension().location(), attacking, points));
            }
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
