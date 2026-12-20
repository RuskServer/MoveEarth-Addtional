package com.ruskserver.moveearth_addtional.industry.routing;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ConduitPreview;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ConduitRoutingPackets {
    private ConduitRoutingPackets() {}

    public static void register(PayloadRegistrar registrar) {
        // Keep the first steam build's optional IDs and codecs as the conduit protocol.
        var routes = registrar.versioned("4.0-steam-pipe-routing-v1").optional();
        routes.playToClient(WireSelection.TYPE,WireSelection.CODEC,(packet,context)->context.enqueueWork(() ->
                com.ruskserver.moveearth_addtional.client.OverheadPreview.sync(packet.selection())));
        routes.playToClient(Umbilical.TYPE,Umbilical.CODEC,(packet,context)->context.enqueueWork(() ->
                com.ruskserver.moveearth_addtional.client.ServiceHoses.receive(packet)));
        routes.playToServer(Click.TYPE, Click.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer server) ConduitRouting.click(server, packet);
        }));
        routes.playToClient(Selection.TYPE, Selection.CODEC, (packet, context) ->
                context.enqueueWork(() -> ConduitPreview.sync(packet)));
        routes.playToClient(ConveyorSelection.TYPE, ConveyorSelection.CODEC, (packet, context) ->
                context.enqueueWork(() -> ConduitPreview.sync(packet.selection(), packet.face())));
    }

    public record WireSelection(Selection selection) implements CustomPacketPayload {
        public static final Type<WireSelection> TYPE = new Type<>(id("wire_selection"));
        static final StreamCodec<FriendlyByteBuf, WireSelection> CODEC = Selection.CODEC.map(WireSelection::new, WireSelection::selection);
        @Override public Type<WireSelection> type() { return TYPE; }
    }

    public record Umbilical(BlockPos from,Direction outlet,BlockPos to,Direction inlet,int player,boolean power,boolean open)
            implements CustomPacketPayload {
        public static final Type<Umbilical> TYPE=new Type<>(id("service_hose"));
        static final StreamCodec<FriendlyByteBuf,Umbilical> CODEC=StreamCodec.of(
                (b,v)->b.writeBlockPos(v.from).writeByte(v.outlet.get3DDataValue()).writeBlockPos(v.to)
                        .writeByte(v.inlet.get3DDataValue()).writeInt(v.player).writeBoolean(v.power).writeBoolean(v.open),
                b->new Umbilical(b.readBlockPos(),Direction.from3DDataValue(b.readByte()),b.readBlockPos(),
                        Direction.from3DDataValue(b.readByte()),b.readInt(),b.readBoolean(),b.readBoolean()));
        @Override public Type<Umbilical> type() {return TYPE;}
    }

    public record Click(BlockHitResult hit, int signature) implements CustomPacketPayload {
        public static final Type<Click> TYPE = new Type<>(id("steam_pipe_route_click"));
        static final StreamCodec<FriendlyByteBuf, Click> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeBlockHitResult(packet.hit());
            buf.writeInt(packet.signature());
        }, buf -> new Click(buf.readBlockHitResult(), buf.readInt()));

        @Override public Type<Click> type() { return TYPE; }
    }

    public record Selection(ResourceLocation dimension, BlockPos start, int slot) implements CustomPacketPayload {
        public static final Type<Selection> TYPE = new Type<>(id("steam_pipe_route_selection"));
        static final StreamCodec<FriendlyByteBuf, Selection> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeResourceLocation(packet.dimension());
            buf.writeNullable(packet.start(), (buffer, pos) -> buffer.writeBlockPos(pos));
            buf.writeVarInt(packet.slot());
        }, buf -> new Selection(buf.readResourceLocation(), buf.readNullable(buffer -> buffer.readBlockPos()), buf.readVarInt()));

        @Override public Type<Selection> type() { return TYPE; }
    }

    public record ConveyorSelection(Selection selection, Direction face) implements CustomPacketPayload {
        public static final Type<ConveyorSelection> TYPE = new Type<>(id("conveyor_route_selection"));
        static final StreamCodec<FriendlyByteBuf, ConveyorSelection> CODEC = StreamCodec.of((buf, packet) -> {
            Selection.CODEC.encode(buf, packet.selection());
            buf.writeByte(packet.face().get2DDataValue());
        }, buf -> new ConveyorSelection(Selection.CODEC.decode(buf), Direction.from2DDataValue(buf.readByte())));

        @Override public Type<ConveyorSelection> type() { return TYPE; }
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, name);
    }
}
