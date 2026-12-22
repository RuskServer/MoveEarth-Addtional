package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;

public final class FlightVisualPackets {
    private FlightVisualPackets() {}

    static final StreamCodec<FriendlyByteBuf, Vec3> VECTOR_CODEC = StreamCodec.of(
            (buf, vector) -> buf.writeDouble(vector.x).writeDouble(vector.y).writeDouble(vector.z),
            buf -> new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));

    public record Jet(BlockPos cell, Direction exhaust, int output, boolean rocket) {
        private static final StreamCodec<FriendlyByteBuf, Jet> CODEC = StreamCodec.of((buf, jet) ->
                buf.writeBlockPos(jet.cell).writeByte(jet.exhaust.get3DDataValue() | (jet.rocket ? 8 : 0)).writeByte(jet.output),
                buf -> {
                    var cell = buf.readBlockPos();
                    int flags = buf.readUnsignedByte();
                    return new Jet(cell, Direction.from3DDataValue(flags & 7), buf.readUnsignedByte(), (flags & 8) != 0);
                });
    }

    public record Exhaust(ResourceLocation dimension, BlockPos anchor, List<Jet> jets) implements CustomPacketPayload {
        public static final Type<Exhaust> TYPE = new Type<>(id("flight_exhaust"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Exhaust> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Exhaust::dimension,
                BlockPos.STREAM_CODEC, Exhaust::anchor,
                Jet.CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list(FlightPackets.MAX_ENGINES + FlightBoosters.MAX_ENGINES)), Exhaust::jets,
                Exhaust::new);
        @Override public Type<Exhaust> type() { return TYPE; }
    }

    public record StressSparks(ResourceLocation dimension, Vec3 position, Vec3 normal, Vec3 velocity, int intensity)
            implements CustomPacketPayload {
        public static final Type<StressSparks> TYPE = new Type<>(id("flight_stress_sparks"));
        private static final StreamCodec<FriendlyByteBuf, StressSparks> CODEC = StreamCodec.of((buf, value) -> {
            buf.writeResourceLocation(value.dimension());
            VECTOR_CODEC.encode(buf, value.position());
            VECTOR_CODEC.encode(buf, value.normal());
            VECTOR_CODEC.encode(buf, value.velocity());
            buf.writeByte(value.intensity());
        }, buf -> new StressSparks(buf.readResourceLocation(), VECTOR_CODEC.decode(buf), VECTOR_CODEC.decode(buf), VECTOR_CODEC.decode(buf),
                buf.readUnsignedByte()));

        @Override public Type<StressSparks> type() { return TYPE; }
    }

    public record HullExhaust(Exhaust exhaust, int generation) implements CustomPacketPayload {
        public static final Type<HullExhaust> TYPE = new Type<>(id("flight_hull_exhaust"));
        private static final StreamCodec<RegistryFriendlyByteBuf, HullExhaust> CODEC = StreamCodec.of(
                (buf, packet) -> {
                    Exhaust.CODEC.encode(buf, packet.exhaust());
                    buf.writeVarInt(packet.generation());
                }, buf -> new HullExhaust(Exhaust.CODEC.decode(buf), buf.readVarInt()));
        @Override public Type<HullExhaust> type() { return TYPE; }
    }

    /** The impact point and normal in the nested effect are hull-local. Velocity remains world-space. */
    public record HullSparks(StressSparks local, BlockPos anchor, int generation) implements CustomPacketPayload {
        public static final Type<HullSparks> TYPE = new Type<>(id("flight_hull_sparks"));
        private static final StreamCodec<FriendlyByteBuf, HullSparks> CODEC = StreamCodec.of(
                (buf, packet) -> {
                    StressSparks.CODEC.encode(buf, packet.local());
                    buf.writeBlockPos(packet.anchor()).writeVarInt(packet.generation());
                }, buf -> new HullSparks(StressSparks.CODEC.decode(buf), buf.readBlockPos(), buf.readVarInt()));
        @Override public Type<HullSparks> type() { return TYPE; }
    }

    public record Launch(HullExhaust nozzles, int seat) implements CustomPacketPayload {
        public static final Type<Launch> TYPE = new Type<>(id("catapult_launch"));
        static final StreamCodec<RegistryFriendlyByteBuf, Launch> CODEC = StreamCodec.composite(
                HullExhaust.CODEC, Launch::nozzles, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Launch::seat, Launch::new);
        @Override public Type<Launch> type() { return TYPE; }
    }

    public record Wings(ResourceLocation dimension, BlockPos anchor, int generation, Vec3 center, Vec3 demand)
            implements CustomPacketPayload {
        public static final Type<Wings> TYPE = new Type<>(id("flight_wings"));
        static final StreamCodec<FriendlyByteBuf, Wings> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Wings::dimension, BlockPos.STREAM_CODEC, Wings::anchor,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Wings::generation,
                VECTOR_CODEC, Wings::center, VECTOR_CODEC, Wings::demand, Wings::new);
        @Override public Type<Wings> type() { return TYPE; }
    }

    public record Breakup(ResourceLocation dimension, BlockPos anchor, int generation, Vec3 rupture, Vec3 velocity)
            implements CustomPacketPayload {
        public static final Type<Breakup> TYPE = new Type<>(id("flight_breakup"));
        static final StreamCodec<FriendlyByteBuf, Breakup> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Breakup::dimension, BlockPos.STREAM_CODEC, Breakup::anchor,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Breakup::generation,
                VECTOR_CODEC, Breakup::rupture, VECTOR_CODEC, Breakup::velocity, Breakup::new);
        @Override public Type<Breakup> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.versioned("catapult-launch-v1").optional().playToClient(Launch.TYPE, Launch.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightExhaustRenderer.launch(value)));
        registrar.versioned("4.0-flight-breakup-v1").optional().playToClient(Breakup.TYPE, Breakup.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.BreakupTrail.spawn(value)));
        registrar.versioned("4.0-flight-wings-v1").optional().playToClient(Wings.TYPE, Wings.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.WingRenderer.update(value)));
        registrar.versioned("4.0-flight-exhaust-v2").optional().playToClient(Exhaust.TYPE, Exhaust.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightExhaustRenderer.update(value)));
        registrar.versioned("4.0-flight-sparks-v1").optional().playToClient(StressSparks.TYPE, StressSparks.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightSparks.spawn(value)));
        var attached = registrar.versioned("4.0-flight-hull-effects-v1").optional();
        attached.playToClient(HullExhaust.TYPE, HullExhaust.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightExhaustRenderer.update(value)));
        attached.playToClient(HullSparks.TYPE, HullSparks.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightSparks.spawn(value)));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
