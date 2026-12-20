package com.ruskserver.moveearth_addtional.network.s2c.other;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ClientPacketHandler;
import com.ruskserver.moveearth_addtional.region.RegionSnapshot;
import com.ruskserver.moveearth_addtional.terrain.SkyRegionAtlas;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** What the region under one player holds, in answer to their hub asking. */
public record S2C_RegionSnapshotPacket(RegionSnapshot snapshot) implements CustomPacketPayload {

    /** Convention material names are short; this is far more than any needs. */
    private static final int MAX_NAME = 64;

    /** More exclusives than any pack is likely to declare. */
    private static final int MAX_MATERIALS = 32;

    public static final Type<S2C_RegionSnapshotPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "region_snapshot"));

    public static final StreamCodec<FriendlyByteBuf, S2C_RegionSnapshotPacket> STREAM_CODEC =
            StreamCodec.of(S2C_RegionSnapshotPacket::encode, S2C_RegionSnapshotPacket::decode);

    private static void encode(FriendlyByteBuf buffer, S2C_RegionSnapshotPacket packet) {
        RegionSnapshot snapshot = packet.snapshot();
        buffer.writeVarInt(snapshot.id());
        writeMaterials(buffer, snapshot.exclusives());
        writeMaterials(buffer, snapshot.elsewhere());
        buffer.writeUtf(snapshot.specialty(), MAX_NAME);
        buffer.writeUtf(snapshot.shortage(), MAX_NAME);
        buffer.writeDouble(snapshot.traceShare());
    }

    private static S2C_RegionSnapshotPacket decode(FriendlyByteBuf buffer) {
        int id = buffer.readVarInt();
        var local = readMaterials(buffer);
        var elsewhere = readMaterials(buffer);
        String specialty = buffer.readUtf(MAX_NAME);
        String shortage = buffer.readUtf(MAX_NAME);
        double traceShare = buffer.readDouble();
        return new S2C_RegionSnapshotPacket(new RegionSnapshot(id, local, elsewhere, specialty, shortage,
                traceShare));
    }

    private static void writeMaterials(FriendlyByteBuf buffer, List<String> materials) {
        List<String> capped = materials.stream().limit(MAX_MATERIALS).toList();
        buffer.writeVarInt(capped.size());
        for (String material : capped) {
            buffer.writeUtf(material, MAX_NAME);
        }
    }

    private static List<String> readMaterials(FriendlyByteBuf buffer) {
        // Read from the network, so the count is clamped before it sizes
        // anything. A wrong length must cost a short list, not an allocation
        // the size of whatever number arrived.
        int count = Math.min(MAX_MATERIALS, Math.max(0, buffer.readVarInt()));
        List<String> materials = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            materials.add(buffer.readUtf(MAX_NAME));
        }
        return materials;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketHandler.handleRegionSnapshot(snapshot));
    }

    /** Optional channel for the sky atlas; the legacy region packet retains its wire format. */
    public record Sky(RegionSnapshot snapshot) implements CustomPacketPayload {
        public static final Type<Sky> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "sky_region_snapshot"));
        public static final StreamCodec<FriendlyByteBuf, Sky> STREAM_CODEC = StreamCodec.of(
                (buffer, packet) -> {
                    buffer.writeVarInt(packet.snapshot.id());
                    writeMaterials(buffer, packet.snapshot.exclusives());
                    writeMaterials(buffer, packet.snapshot.elsewhere());
                },
                buffer -> new Sky(new RegionSnapshot(buffer.readVarInt(), readMaterials(buffer),
                        readMaterials(buffer), "", "", 0.0, true)));

        @Override
        public Type<Sky> type() {
            return TYPE;
        }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> ClientPacketHandler.handleRegionSnapshot(snapshot));
        }
    }

    public record SkyAtlas(RegionSnapshot snapshot) implements CustomPacketPayload {
        public static final Type<SkyAtlas> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "sky_region_atlas"));
        public static final StreamCodec<FriendlyByteBuf, SkyAtlas> STREAM_CODEC =
                StreamCodec.of(SkyAtlas::encode, SkyAtlas::decode);

        private static void encode(FriendlyByteBuf buffer, SkyAtlas packet) {
            buffer.writeVarInt(packet.snapshot.id());
            var provinces = packet.snapshot.provinces();
            buffer.writeVarInt(provinces.size());
            for (var province : provinces) {
                buffer.writeVarInt(province.id());
                int count = Math.min(MAX_MATERIALS, province.supplies().size());
                buffer.writeVarInt(count);
                for (int index = 0; index < count; index++) {
                    var supply = province.supplies().get(index);
                    buffer.writeUtf(supply.material(), MAX_NAME);
                    buffer.writeVarInt(supply.sites());
                    buffer.writeBoolean(supply.common());
                }
            }
        }

        private static SkyAtlas decode(FriendlyByteBuf buffer) {
            int current = readRange(buffer, 0, SkyRegionAtlas.REGION_COUNT);
            int count = readRange(buffer, 0, SkyRegionAtlas.REGION_COUNT);
            var provinces = new ArrayList<RegionSnapshot.PlantProvince>(count);
            for (int i = 0; i < count; i++) {
                int id = readRange(buffer, 1, SkyRegionAtlas.REGION_COUNT);
                int materialCount = readRange(buffer, 0, MAX_MATERIALS);
                var supplies = new ArrayList<RegionSnapshot.PlantSupply>(materialCount);
                for (int j = 0; j < materialCount; j++) {
                    supplies.add(new RegionSnapshot.PlantSupply(buffer.readUtf(MAX_NAME),
                            readRange(buffer, 1, 1024), buffer.readBoolean()));
                }
                provinces.add(new RegionSnapshot.PlantProvince(id, supplies));
            }
            return new SkyAtlas(RegionSnapshot.skyAtlas(current, provinces));
        }

        private static int readRange(FriendlyByteBuf buffer, int min, int max) {
            int value = buffer.readVarInt();
            if (value < min || value > max) throw new DecoderException("Invalid sky region atlas value: " + value);
            return value;
        }

        @Override
        public Type<SkyAtlas> type() {
            return TYPE;
        }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> ClientPacketHandler.handleRegionSnapshot(snapshot));
        }
    }
}
