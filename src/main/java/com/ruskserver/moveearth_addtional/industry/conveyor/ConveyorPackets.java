package com.ruskserver.moveearth_addtional.industry.conveyor;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ConveyorCargoRenderer;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ConveyorPackets {
    private ConveyorPackets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.optional().playToClient(Cargo.TYPE, Cargo.CODEC, (packet, context) ->
                context.enqueueWork(() -> ConveyorCargoRenderer.receive(packet)));
    }

    public record Cargo(ResourceLocation dimension, List<Vec3> path, ItemStack stack, int ticks) implements CustomPacketPayload {
        public static final Type<Cargo> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "conveyor_cargo"));

        static final StreamCodec<RegistryFriendlyByteBuf, Cargo> CODEC = StreamCodec.of((buf, packet) -> {
            buf.writeResourceLocation(packet.dimension());
            buf.writeCollection(packet.path(), (out, pos) -> {
                out.writeDouble(pos.x);
                out.writeDouble(pos.y);
                out.writeDouble(pos.z);
            });
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, packet.stack());
            buf.writeVarInt(packet.ticks());
        }, buf -> new Cargo(buf.readResourceLocation(), buf.readCollection(
                net.minecraft.network.FriendlyByteBuf.limitValue(java.util.ArrayList::new, ConduitRoute.MAX_POSITIONS),
                in -> new Vec3(in.readDouble(), in.readDouble(), in.readDouble())),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt()));

        @Override public Type<Cargo> type() { return TYPE; }
    }
}
