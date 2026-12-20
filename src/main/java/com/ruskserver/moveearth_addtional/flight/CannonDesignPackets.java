package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class CannonDesignPackets {
    private CannonDesignPackets() {}

    public record OpenCannonDesigner(ResourceLocation dimension, BlockPos table) implements CustomPacketPayload {
        public static final Type<OpenCannonDesigner> TYPE = new Type<>(id("open_cannon_designer"));
        private static final StreamCodec<FriendlyByteBuf, OpenCannonDesigner> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, OpenCannonDesigner::dimension,
                BlockPos.STREAM_CODEC, OpenCannonDesigner::table, OpenCannonDesigner::new);
        @Override public Type<OpenCannonDesigner> type() { return TYPE; }
    }

    public record ExportCannonBlueprint(CannonDesign design, ResourceLocation dimension, BlockPos table) implements CustomPacketPayload {
        public static final Type<ExportCannonBlueprint> TYPE = new Type<>(id("export_cannon_blueprint"));
        private static final StreamCodec<FriendlyByteBuf, ExportCannonBlueprint> CODEC = StreamCodec.of(
                (buf, packet) -> {
                    var d = packet.design;
                    buf.writeShort(d.caliber()).writeShort(d.casing()).writeByte(d.barrel()).writeByte(d.reinforcement());
                    buf.writeByte(d.action()).writeByte(d.feed()).writeByte(d.barrels()).writeByte(d.profile());
                    buf.writeByte(d.muzzle()).writeBoolean(d.rifling());
                    buf.writeResourceLocation(packet.dimension).writeBlockPos(packet.table);
                }, buf -> {
                    var tag = new net.minecraft.nbt.CompoundTag();
                    tag.putIntArray("Dimensions", new int[]{buf.readUnsignedShort(), buf.readUnsignedShort(),
                            buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUnsignedByte(),
                            buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUnsignedByte()});
                    tag.putBoolean("Rifling", buf.readBoolean());
                    return new ExportCannonBlueprint(CannonDesign.read(tag), buf.readResourceLocation(), buf.readBlockPos());
                });

        @Override public Type<ExportCannonBlueprint> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        DesignTableBlock.registerDesigner(registrar, "cannon-designer-v3",
                OpenCannonDesigner.TYPE, OpenCannonDesigner.CODEC,
                value -> com.ruskserver.moveearth_addtional.client.flight.CannonDesignerScreen.open(
                        value.dimension(), value.table()),
                ExportCannonBlueprint.TYPE, ExportCannonBlueprint.CODEC,
                (player, value) -> CannonDesignTableBlock.exportBlueprint(
                        player, value.design(), value.dimension(), value.table()));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
