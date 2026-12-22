package com.ruskserver.moveearth_addtional.s2.map;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapClient;
import com.ruskserver.moveearth_addtional.s2.territory.ClaimArea;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public final class WorldMapPackets {
    public static final int PAGE_SIZE = 256;
    public static final int MAX_NOTE_POINTS = 32;
    public static final int MAX_LABEL = 48;
    private WorldMapPackets() {}

    public static void register(PayloadRegistrar payloads) {
        var map = payloads.versioned("4.0-common-map-v2").optional();
        map.playToServer(Request.TYPE, Request.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorldMapService.request(player, packet);
        }));
        map.playToServer(Edit.TYPE, Edit.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorldMapService.edit(player, packet);
        }));
        map.playToServer(AreaClaim.TYPE, AreaClaim.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorldMapService.claimArea(player, packet);
        }));
        var quotes = payloads.versioned("4.0-claim-quote-v1").optional();
        quotes.playToServer(QuoteRequest.TYPE, QuoteRequest.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorldMapService.quote(player,packet);
        }));
        quotes.playToClient(Quote.TYPE,Quote.CODEC,(packet,context) ->
                context.enqueueWork(() -> WorldMapClient.quote(packet)));
        var markers = payloads.versioned("4.0-map-live-markers-v2").optional();
        markers.playToServer(MarkerRequest.TYPE, MarkerRequest.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorldMapMarkers.send(player, packet);
        }));
        markers.playToClient(MarkerPage.TYPE, MarkerPage.CODEC, (packet, context) ->
                context.enqueueWork(() -> WorldMapClient.markers(packet)));
        var surface = payloads.versioned("4.0-common-surface-v2").optional();
        surface.playToServer(TerrainRequest.TYPE, TerrainRequest.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorldMapTerrain.send(player, packet);
        }));
        surface.playToClient(TerrainPage.TYPE, TerrainPage.CODEC, (packet, context) ->
                context.enqueueWork(() -> WorldMapClient.terrain(packet)));
        payloads.versioned("4.0-map-capital-land-v2").optional()
                .playToClient(CapitalLandPage.TYPE, CapitalLandPage.CODEC, (packet, context) ->
                        context.enqueueWork(() -> WorldMapClient.capitalLand(packet)));
        payloads.versioned("4.0-map-plant-resources-v1").optional()
                .playToClient(PlantResourcePage.TYPE, PlantResourcePage.CODEC, (packet, context) ->
                        context.enqueueWork(() -> WorldMapClient.plantResources(packet)));
        payloads.versioned("4.0-map-vaults-v1").optional()
                .playToClient(VaultPage.TYPE, VaultPage.CODEC, (packet, context) ->
                        context.enqueueWork(() -> WorldMapClient.vaults(packet)));
        map.playToClient(Page.TYPE, Page.CODEC, (packet, context) ->
                context.enqueueWork(() -> WorldMapClient.accept(packet)));
        map.playToClient(Feedback.TYPE, Feedback.CODEC, (packet, context) ->
                context.enqueueWork(() -> WorldMapClient.feedback(packet)));
    }

    public enum MarkerKind { PLAYER, VEHICLE }

    public record Marker(MarkerKind kind, double x, double z, String label, UUID id, int altitude,
                         float heading, boolean own, float span, int[] mask) {
        private void write(FriendlyByteBuf buf) {
            buf.writeEnum(kind).writeDouble(x).writeDouble(z).writeUtf(label, MAX_LABEL);
            buf.writeUUID(id).writeVarInt(altitude).writeFloat(heading).writeBoolean(own).writeFloat(span);
            if (span > 0) for (int row : mask) buf.writeInt(row);
        }

        static Marker read(FriendlyByteBuf buf) {
            var kind = buf.readEnum(MarkerKind.class);
            double x = buf.readDouble(), z = buf.readDouble();
            String name = buf.readUtf(MAX_LABEL);
            UUID id = buf.readUUID();
            int y = buf.readVarInt();
            float heading = buf.readFloat();
            boolean own = buf.readBoolean();
            float span = buf.readFloat();
            int[] mask = new int[span > 0 ? 32 : 0];
            for (int i=0; i<mask.length; i++) mask[i] = buf.readInt();
            return new Marker(kind,x,z,name,id,y,heading,own,span,mask);
        }
    }

    public record MarkerRequest(ResourceLocation dimension, int id) implements CustomPacketPayload {
        public static final Type<MarkerRequest> TYPE = new Type<>(WorldMapPackets.id("common_map_marker_request_v2"));
        static final StreamCodec<FriendlyByteBuf, MarkerRequest> CODEC = StreamCodec.of(
                (buf, request) -> buf.writeResourceLocation(request.dimension).writeVarInt(request.id),
                buf -> new MarkerRequest(buf.readResourceLocation(), buf.readVarInt()));
        @Override public Type<MarkerRequest> type() { return TYPE; }
    }

    public record MarkerPage(ResourceLocation dimension, int id, boolean last, List<Marker> markers)
            implements CustomPacketPayload {
        public static final Type<MarkerPage> TYPE = new Type<>(WorldMapPackets.id("common_map_marker_page_v2"));
        static final StreamCodec<FriendlyByteBuf, MarkerPage> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeResourceLocation(packet.dimension).writeVarInt(packet.id).writeBoolean(packet.last);
            buf.writeCollection(packet.markers, (out, marker) -> marker.write(out));
        }, buf -> new MarkerPage(buf.readResourceLocation(), buf.readVarInt(), buf.readBoolean(),
                readList(buf, PAGE_SIZE, Marker::read)));
        @Override public Type<MarkerPage> type() { return TYPE; }
    }

    public enum Kind { CLAIM, CAPITAL, OUTPOST, PLANT }
    public enum Action { CLAIM, UNCLAIM, SAVE_NOTE, DELETE_NOTE }
    public enum Visibility { PERSONAL, NATION }
    public enum Shape { PIN, TEXT, LINE, AREA }

    public record Feature(Kind kind, int x, int z, int endX, int y, int color, String label) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeEnum(kind);
            buffer.writeInt(x);
            buffer.writeInt(z);
            buffer.writeInt(endX);
            buffer.writeVarInt(y);
            buffer.writeInt(color);
            buffer.writeUtf(label, 96);
        }

        static Feature read(FriendlyByteBuf buffer) {
            return new Feature(buffer.readEnum(Kind.class), buffer.readInt(), buffer.readInt(), buffer.readInt(),
                    buffer.readVarInt(), buffer.readInt(), buffer.readUtf(96));
        }
    }

    public record Note(UUID id, Visibility visibility, Shape shape, String label, List<BlockPos> points, boolean editable) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(id);
            buffer.writeEnum(visibility);
            buffer.writeEnum(shape);
            buffer.writeUtf(label, MAX_LABEL);
            buffer.writeCollection(points, (buf, pos) -> buf.writeBlockPos(pos));
            buffer.writeBoolean(editable);
        }

        static Note read(FriendlyByteBuf buffer) {
            return new Note(buffer.readUUID(), buffer.readEnum(Visibility.class), buffer.readEnum(Shape.class),
                    buffer.readUtf(MAX_LABEL), readList(buffer, MAX_NOTE_POINTS, buf -> buf.readBlockPos()), buffer.readBoolean());
        }
    }

    public record Request(ResourceLocation dimension, int requestId, long knownFingerprint) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("common_map_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeVarInt(packet.requestId);
            buffer.writeLong(packet.knownFingerprint);
        }, buffer -> new Request(buffer.readResourceLocation(), buffer.readVarInt(), buffer.readLong()));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Edit(ResourceLocation dimension, Action action, UUID noteId, Visibility visibility, Shape shape,
                       String label, List<BlockPos> points) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = new Type<>(id("common_map_edit"));
        static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeEnum(packet.action);
            buffer.writeUUID(packet.noteId);
            buffer.writeEnum(packet.visibility);
            buffer.writeEnum(packet.shape);
            buffer.writeUtf(packet.label, MAX_LABEL);
            buffer.writeCollection(packet.points, (buf, pos) -> buf.writeBlockPos(pos));
        }, buffer -> new Edit(buffer.readResourceLocation(), buffer.readEnum(Action.class), buffer.readUUID(),
                buffer.readEnum(Visibility.class), buffer.readEnum(Shape.class), buffer.readUtf(MAX_LABEL),
                readList(buffer, MAX_NOTE_POINTS, buf -> buf.readBlockPos())));
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Page(ResourceLocation dimension, int requestId, long fingerprint, boolean last, boolean canClaim, boolean canShare,
                       String home, List<Feature> features, List<Note> notes) implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(id("common_map_page"));
        static final StreamCodec<FriendlyByteBuf, Page> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeVarInt(packet.requestId);
            buffer.writeLong(packet.fingerprint);
            buffer.writeBoolean(packet.last);
            buffer.writeBoolean(packet.canClaim);
            buffer.writeBoolean(packet.canShare);
            buffer.writeUtf(packet.home, 96);
            buffer.writeCollection(packet.features, (buf, feature) -> feature.write(buf));
            buffer.writeCollection(packet.notes, (buf, note) -> note.write(buf));
        }, buffer -> new Page(buffer.readResourceLocation(), buffer.readVarInt(), buffer.readLong(), buffer.readBoolean(),
                buffer.readBoolean(), buffer.readBoolean(), buffer.readUtf(96), readList(buffer, PAGE_SIZE, Feature::read), readList(buffer, PAGE_SIZE, Note::read)));
        @Override public Type<Page> type() { return TYPE; }
    }

    public record CapitalLand(long center, int mask) {
        private void write(FriendlyByteBuf buffer) {
            buffer.writeLong(center).writeVarInt(mask);
        }

        private static CapitalLand read(FriendlyByteBuf buffer) {
            return new CapitalLand(buffer.readLong(), buffer.readVarInt());
        }
    }

    public record CapitalLandPage(ResourceLocation dimension, int requestId, List<CapitalLand> islands, boolean islandClaims)
            implements CustomPacketPayload {
        public static final Type<CapitalLandPage> TYPE = new Type<>(id("common_map_capital_land"));
        private static final StreamCodec<FriendlyByteBuf, CapitalLandPage> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension).writeVarInt(packet.requestId);
            buffer.writeCollection(packet.islands, (out, island) -> island.write(out));
            buffer.writeBoolean(packet.islandClaims);
        }, buffer -> new CapitalLandPage(buffer.readResourceLocation(), buffer.readVarInt(),
                readList(buffer, 1024, CapitalLand::read), buffer.readBoolean()));

        @Override public Type<CapitalLandPage> type() { return TYPE; }
    }

    public record PlantResource(BlockPos pos, ResourceLocation item) {
        private void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(pos).writeResourceLocation(item);
        }

        private static PlantResource read(FriendlyByteBuf buffer) {
            return new PlantResource(buffer.readBlockPos(), buffer.readResourceLocation());
        }
    }

    public record PlantResourcePage(ResourceLocation dimension, int requestId, boolean last, List<PlantResource> resources)
            implements CustomPacketPayload {
        public static final Type<PlantResourcePage> TYPE = new Type<>(id("common_map_plant_resources"));
        static final StreamCodec<FriendlyByteBuf, PlantResourcePage> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension).writeVarInt(packet.requestId).writeBoolean(packet.last);
            buffer.writeCollection(packet.resources, (out, resource) -> resource.write(out));
        }, buffer -> new PlantResourcePage(buffer.readResourceLocation(), buffer.readVarInt(), buffer.readBoolean(),
                readList(buffer, PAGE_SIZE, PlantResource::read)));

        @Override public Type<PlantResourcePage> type() { return TYPE; }
    }

    public record VaultPage(ResourceLocation dimension, int requestId, List<BlockPos> sites)
            implements CustomPacketPayload {
        public static final Type<VaultPage> TYPE = new Type<>(id("common_map_vaults"));
        static final StreamCodec<FriendlyByteBuf, VaultPage> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension).writeVarInt(packet.requestId);
            buffer.writeCollection(packet.sites, (out, pos) -> out.writeBlockPos(pos));
        }, buffer -> new VaultPage(buffer.readResourceLocation(), buffer.readVarInt(),
                readList(buffer, PAGE_SIZE, in -> in.readBlockPos())));

        @Override public Type<VaultPage> type() { return TYPE; }
    }

    public record QuoteRequest(int idNumber, AreaClaim claim) implements CustomPacketPayload {
        public static final Type<QuoteRequest> TYPE = new Type<>(id("claim_quote_request"));
        static final StreamCodec<FriendlyByteBuf, QuoteRequest> CODEC = StreamCodec.of((b,p) -> {
            b.writeInt(p.idNumber);
            AreaClaim.CODEC.encode(b,p.claim);
        }, b -> new QuoteRequest(b.readInt(),AreaClaim.CODEC.decode(b)));
        @Override public Type<QuoteRequest> type() { return TYPE; }
    }

    public record Quote(int idNumber, int added, long before, long after) implements CustomPacketPayload {
        public static final Type<Quote> TYPE = new Type<>(id("claim_quote"));
        static final StreamCodec<FriendlyByteBuf, Quote> CODEC = StreamCodec.of((b,p) -> {
            b.writeInt(p.idNumber).writeInt(p.added).writeLong(p.before).writeLong(p.after);
        }, b -> new Quote(b.readInt(),b.readInt(),b.readLong(),b.readLong()));
        @Override public Type<Quote> type() { return TYPE; }
    }

    public record AreaClaim(ResourceLocation dimension, ClaimArea area) implements CustomPacketPayload {
        public static final Type<AreaClaim> TYPE = new Type<>(id("common_map_area_claim"));
        static final StreamCodec<FriendlyByteBuf, AreaClaim> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeInt(packet.area.minX());
            buffer.writeInt(packet.area.minZ());
            buffer.writeInt(packet.area.maxX());
            buffer.writeInt(packet.area.maxZ());
        }, buffer -> new AreaClaim(buffer.readResourceLocation(),
                new ClaimArea(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt())));
        @Override public Type<AreaClaim> type() { return TYPE; }
    }

    public static final int TILE_SIDE = 32;
    public static final int MIN_DETAIL = 0;
    public static final int MAX_DETAIL = 8;

    public record Tile(int x, int z, int detail) {
        public int step() { return 1 << detail; }
        public int span() { return step() * TILE_SIDE; }
        public boolean valid() {
            if (detail < MIN_DETAIL || detail > MAX_DETAIL) return false;
            long span = span();
            return Math.abs(x * span) <= 30_000_000L + span && Math.abs(z * span) <= 30_000_000L + span;
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeInt(x).writeInt(z).writeByte(detail);
        }

        private static Tile read(FriendlyByteBuf buffer) {
            return new Tile(buffer.readInt(), buffer.readInt(), buffer.readUnsignedByte());
        }
    }

    public record TerrainRequest(ResourceLocation dimension, Tile tile) implements CustomPacketPayload {
        public static final Type<TerrainRequest> TYPE = new Type<>(id("common_map_terrain_request"));
        static final StreamCodec<FriendlyByteBuf, TerrainRequest> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            packet.tile.write(buffer);
        }, buffer -> new TerrainRequest(buffer.readResourceLocation(), Tile.read(buffer)));
        @Override public Type<TerrainRequest> type() { return TYPE; }
    }

    public record TerrainPage(ResourceLocation dimension, Tile tile, boolean complete, int[] pixels) implements CustomPacketPayload {
        public static final Type<TerrainPage> TYPE = new Type<>(id("common_map_terrain_page"));
        static final StreamCodec<FriendlyByteBuf, TerrainPage> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            packet.tile.write(buffer);
            buffer.writeBoolean(packet.complete);
            for (int pixel : packet.pixels) buffer.writeInt(pixel);
        }, buffer -> {
            var dimension = buffer.readResourceLocation();
            var tile = Tile.read(buffer);
            boolean complete = buffer.readBoolean();
            int[] pixels = new int[TILE_SIDE * TILE_SIDE];
            for (int i = 0; i < pixels.length; i++) pixels[i] = buffer.readInt();
            return new TerrainPage(dimension, tile, complete, pixels);
        });
        @Override public Type<TerrainPage> type() { return TYPE; }
    }

    public record Feedback(String key, boolean success) implements CustomPacketPayload {
        static final Type<Feedback> TYPE = new Type<>(id("common_map_feedback"));
        static final StreamCodec<FriendlyByteBuf, Feedback> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeUtf(packet.key, 40);
            buffer.writeBoolean(packet.success);
        }, buffer -> new Feedback(buffer.readUtf(40), buffer.readBoolean()));
        @Override public Type<Feedback> type() { return TYPE; }
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, name);
    }

    private static <T> List<T> readList(FriendlyByteBuf buffer, int max, Function<FriendlyByteBuf, T> reader) {
        int size = buffer.readVarInt();
        if (size < 0 || size > max) throw new IllegalArgumentException("Invalid world map list length");
        var entries = new ArrayList<T>(size);
        for (int i = 0; i < size; i++) entries.add(reader.apply(buffer));
        return List.copyOf(entries);
    }
}
