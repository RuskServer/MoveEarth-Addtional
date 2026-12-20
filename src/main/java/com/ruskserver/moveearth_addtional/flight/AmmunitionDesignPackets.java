package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class AmmunitionDesignPackets {
    private AmmunitionDesignPackets() {}

    public record Open(ResourceLocation dimension, BlockPos table) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(id("open_ammunition_designer"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Open::dimension, BlockPos.STREAM_CODEC, Open::table, Open::new);

        @Override public Type<Open> type() { return TYPE; }
    }

    public record Export(AmmunitionDesign design, ResourceLocation dimension, BlockPos table) implements CustomPacketPayload {
        public static final Type<Export> TYPE = new Type<>(id("export_ammunition_blueprint"));
        private static final StreamCodec<FriendlyByteBuf, Export> CODEC = StreamCodec.of(
                (buf, packet) -> buf.writeShort(packet.design.caliber()).writeShort(packet.design.casing())
                        .writeByte(packet.design.kind().ordinal()).writeByte(packet.design.tracer().ordinal())
                        .writeResourceLocation(packet.dimension()).writeBlockPos(packet.table()),
                buf -> new Export(AmmunitionDesign.decode(buf.readUnsignedShort(), buf.readUnsignedShort(),
                        buf.readUnsignedByte(), buf.readUnsignedByte()), buf.readResourceLocation(), buf.readBlockPos()));

        @Override public Type<Export> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        DesignTableBlock.registerDesigner(registrar, "ammunition-designer-v1",
                Open.TYPE, Open.CODEC,
                value -> com.ruskserver.moveearth_addtional.client.flight.AmmunitionDesignerScreen.open(
                        value.dimension(), value.table()),
                Export.TYPE, Export.CODEC,
                (player, value) -> AmmunitionDesignTableBlock.exportBlueprint(
                        player, value.design(), value.dimension(), value.table()));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
