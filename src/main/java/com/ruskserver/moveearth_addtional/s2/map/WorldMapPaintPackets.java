package com.ruskserver.moveearth_addtional.s2.map;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapPaintClient;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;
import java.util.UUID;

public final class WorldMapPaintPackets {
    public static final int MAX_POINTS = 128;
    public static final int MAX_BATCH = 32;
    public static final int PAGE_SIZE = 32;
    private WorldMapPaintPackets() { }

    public record Stroke(UUID id, boolean shared, int color, int width, List<BlockPos> points) {
        public Stroke { points = List.copyOf(points); }
        void write(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeBoolean(shared);
            buf.writeInt(color);
            buf.writeVarInt(width);
            buf.writeCollection(points, (out, pos) -> out.writeBlockPos(pos));
        }
        static Stroke read(FriendlyByteBuf buf) {
            return new Stroke(buf.readUUID(), buf.readBoolean(), buf.readInt(), buf.readVarInt(),
                    readList(buf, MAX_POINTS, in -> in.readBlockPos()));
        }
    }

    public record Request(ResourceLocation dimension, int serial, long fingerprint) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("map_paint_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> {
            b.writeResourceLocation(p.dimension); b.writeVarInt(p.serial); b.writeLong(p.fingerprint);
        }, b -> new Request(b.readResourceLocation(), b.readVarInt(), b.readLong()));
        @Override public Type<Request> type() { return TYPE; }
    }

    /** Compare-and-swap of complete strokes prevents undo from overwriting another editor's changes. */
    public record Edit(ResourceLocation dimension, UUID operation, List<Stroke> before, List<Stroke> after)
            implements CustomPacketPayload {
        public static final Type<Edit> TYPE = new Type<>(id("map_paint_edit"));
        static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of((b, p) -> {
            b.writeResourceLocation(p.dimension); b.writeUUID(p.operation);
            b.writeCollection(p.before, (out, stroke) -> stroke.write(out));
            b.writeCollection(p.after, (out, stroke) -> stroke.write(out));
        }, b -> new Edit(b.readResourceLocation(), b.readUUID(), readList(b, MAX_BATCH, Stroke::read),
                readList(b, MAX_BATCH, Stroke::read)));
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Page(ResourceLocation dimension, int serial, long fingerprint, boolean last, UUID nation, boolean canShare,
                       List<Stroke> strokes) implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(id("map_paint_page"));
        static final StreamCodec<FriendlyByteBuf, Page> CODEC = StreamCodec.of((b, p) -> {
            b.writeResourceLocation(p.dimension); b.writeVarInt(p.serial); b.writeLong(p.fingerprint); b.writeBoolean(p.last);
            b.writeNullable(p.nation, (out, uuid) -> out.writeUUID(uuid)); b.writeBoolean(p.canShare);
            b.writeCollection(p.strokes, (out, stroke) -> stroke.write(out));
        }, b -> new Page(b.readResourceLocation(), b.readVarInt(), b.readLong(), b.readBoolean(),
                b.readNullable(in -> in.readUUID()), b.readBoolean(), readList(b, PAGE_SIZE, Stroke::read)));
        @Override public Type<Page> type() { return TYPE; }
    }

    public record Result(ResourceLocation dimension, UUID operation, String error) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(id("map_paint_result"));
        static final StreamCodec<FriendlyByteBuf, Result> CODEC = StreamCodec.of((b, p) -> {
            b.writeResourceLocation(p.dimension); b.writeUUID(p.operation); b.writeUtf(p.error, 32);
        }, b -> new Result(b.readResourceLocation(), b.readUUID(), b.readUtf(32)));
        @Override public Type<Result> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        var channel = registrar.versioned("4.0-map-paint-v1").optional();
        channel.playToServer(Request.TYPE, Request.CODEC, (p, c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player) WorldMapPaintStore.request(player, p);
        }));
        channel.playToServer(Edit.TYPE, Edit.CODEC, (p, c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player) WorldMapPaintStore.edit(player, p);
        }));
        channel.playToClient(Page.TYPE, Page.CODEC, (p, c) -> c.enqueueWork(() -> WorldMapPaintClient.accept(p)));
        channel.playToClient(Result.TYPE, Result.CODEC, (p, c) -> c.enqueueWork(() -> WorldMapPaintClient.result(p)));
    }

    private static ResourceLocation id(String value) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, value);
    }

    private static <T> List<T> readList(FriendlyByteBuf buf, int limit,
                                      java.util.function.Function<FriendlyByteBuf, T> read) {
        int count = buf.readVarInt();
        if (count < 0 || count > limit) throw new IllegalArgumentException("Invalid map paint length");
        var values = new java.util.ArrayList<T>(count);
        for (int i = 0; i < count; i++) values.add(read.apply(buf));
        return List.copyOf(values);
    }
}
