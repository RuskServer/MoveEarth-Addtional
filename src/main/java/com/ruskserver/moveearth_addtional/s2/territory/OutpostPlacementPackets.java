package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.NationFoundationClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

public final class OutpostPlacementPackets {
    private OutpostPlacementPackets() {}

    public static void register(PayloadRegistrar registrar) {
        var placement = registrar.versioned("4.0-outpost-placement-v1").optional();
        placement.playToClient(Open.TYPE, Open.CODEC, (packet, context) ->
                context.enqueueWork(() -> NationFoundationClientState.beginOutpost(packet)));
        placement.playToServer(Select.TYPE, Select.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) TerritoryClaimCommands.selectOutpost(player, packet);
        }));
        placement.playToClient(Result.TYPE, Result.CODEC, (packet, context) ->
                context.enqueueWork(() -> NationFoundationClientState.outpostResult(packet)));
    }

    public record Open(UUID selectionId, ResourceLocation dimension, ChunkPos chunk) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(id("outpost_placement_open"));
        static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeUUID(packet.selectionId);
            buf.writeResourceLocation(packet.dimension);
            buf.writeLong(packet.chunk.toLong());
        }, buf -> new Open(buf.readUUID(), buf.readResourceLocation(), new ChunkPos(buf.readLong())));
        @Override public Type<Open> type() { return TYPE; }
    }

    /** A null position cancels the selection. */
    public record Select(UUID selectionId, BlockPos pos) implements CustomPacketPayload {
        static final Type<Select> TYPE = new Type<>(id("outpost_placement_select"));
        static final StreamCodec<FriendlyByteBuf, Select> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeUUID(packet.selectionId);
            buf.writeNullable(packet.pos, (out, pos) -> out.writeBlockPos(pos));
        }, buf -> new Select(buf.readUUID(), buf.readNullable(in -> in.readBlockPos())));
        @Override public Type<Select> type() { return TYPE; }
    }

    public record Result(UUID selectionId, boolean close) implements CustomPacketPayload {
        static final Type<Result> TYPE = new Type<>(id("outpost_placement_result"));
        static final StreamCodec<FriendlyByteBuf, Result> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeUUID(packet.selectionId);
            buf.writeBoolean(packet.close);
        }, buf -> new Result(buf.readUUID(), buf.readBoolean()));
        @Override public Type<Result> type() { return TYPE; }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
