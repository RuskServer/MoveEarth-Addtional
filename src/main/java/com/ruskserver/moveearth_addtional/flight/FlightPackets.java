package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class FlightPackets {
    public static final int MAX_ENGINES = 192;
    private FlightPackets() {}

    public record EngineToggle(int seat) implements CustomPacketPayload {
        public static final Type<EngineToggle> TYPE = new Type<>(id("flight_engine_toggle"));
        private static final StreamCodec<FriendlyByteBuf, EngineToggle> CODEC = StreamCodec.of(
                (buf, packet) -> buf.writeVarInt(packet.seat), buf -> new EngineToggle(buf.readVarInt()));
        @Override public Type<EngineToggle> type() { return TYPE; }
    }

    public record Input(int seat, int controls, float heading, float pitch) implements CustomPacketPayload {
        public static final Type<Input> TYPE = new Type<>(id("flight_input"));
        private static final StreamCodec<FriendlyByteBuf, Input> CODEC = StreamCodec.of(
                (buf, value) -> buf.writeVarInt(value.seat).writeByte(value.controls).writeFloat(value.heading).writeFloat(value.pitch),
                buf -> new Input(buf.readVarInt(), buf.readUnsignedByte(), buf.readFloat(), buf.readFloat()));
        @Override public Type<Input> type() { return TYPE; }
    }

    public record Telemetry(int seat, float altitude, float speed, float climb, float heading, float targetHeading,
                            float pitch, float targetPitch, float bank, float targetBank,
                            int engines, int blocked, float lift, float output, int fuel, int warnings,
                            int boostersReady, int boostersBurning, int boostersUnavailable, int boosterTicks, boolean powered, int settings, int throttle, float incidence, boolean stall)
            implements CustomPacketPayload {
        public static final Type<Telemetry> TYPE = new Type<>(id("flight_telemetry"));
        private static final StreamCodec<FriendlyByteBuf, Telemetry> CODEC = StreamCodec.of((buf, value) ->
                buf.writeVarInt(value.seat).writeFloat(value.altitude).writeFloat(value.speed).writeFloat(value.climb)
                        .writeFloat(value.heading).writeFloat(value.targetHeading).writeFloat(value.pitch)
                        .writeFloat(value.targetPitch).writeFloat(value.bank).writeFloat(value.targetBank)
                        .writeVarInt(value.engines)
                        .writeVarInt(value.blocked).writeFloat(value.lift).writeFloat(value.output).writeByte(value.fuel).writeByte(value.warnings)
                        .writeVarInt(value.boostersReady).writeVarInt(value.boostersBurning)
                        .writeVarInt(value.boostersUnavailable).writeVarInt(value.boosterTicks).writeBoolean(value.powered)
                        .writeVarInt(value.settings).writeByte(value.throttle).writeFloat(value.incidence).writeBoolean(value.stall),
                buf -> new Telemetry(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readVarInt(), buf.readVarInt(),
                        buf.readFloat(), buf.readFloat(),
                        buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readVarInt(), buf.readVarInt(),
                        buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                        buf.readVarInt(), buf.readUnsignedByte(), buf.readFloat(), buf.readBoolean()));
        @Override public Type<Telemetry> type() { return TYPE; }
    }

    private static void writeDesign(FriendlyByteBuf b, CannonDesign d) {
        b.writeShort(d.caliber()).writeShort(d.casing()).writeByte(d.barrel()).writeByte(d.reinforcement())
                .writeByte(d.action()).writeByte(d.feed()).writeByte(d.barrels()).writeByte(d.profile())
                .writeByte(d.muzzle()).writeBoolean(d.rifling());
    }

    private static CannonDesign readDesign(FriendlyByteBuf b) {
        return new CannonDesign(b.readUnsignedShort(), b.readUnsignedShort(), b.readUnsignedByte(), b.readUnsignedByte(),
                b.readUnsignedByte(), b.readUnsignedByte(), b.readUnsignedByte(), b.readUnsignedByte(),
                b.readUnsignedByte(), b.readBoolean());
    }

    // Null retains the original all-mounts mode. Never use a client design as a source of gameplay values.
    public record WeaponControl(int seat, boolean firing, CannonDesign selected) implements CustomPacketPayload {
        public static final Type<WeaponControl> TYPE = new Type<>(id("flight_weapon_trigger"));
        static final StreamCodec<FriendlyByteBuf, WeaponControl> CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeVarInt(p.seat).writeBoolean(p.firing);
                    b.writeNullable(p.selected, FlightPackets::writeDesign);
                }, b -> new WeaponControl(b.readVarInt(), b.readBoolean(), b.readNullable(FlightPackets::readDesign)));
        @Override public Type<WeaponControl> type() { return TYPE; }
    }

    public record Group(CannonDesign design, int count, int loaded, int reserve) {}

    public record WeaponStatus(int seat, int loaded, int reserve, java.util.List<Group> groups) implements CustomPacketPayload {
        public static final Type<WeaponStatus> TYPE = new Type<>(id("flight_weapon_group"));
        static final StreamCodec<FriendlyByteBuf, WeaponStatus> CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeVarInt(p.seat).writeVarInt(p.loaded).writeVarInt(p.reserve);
                    b.writeCollection(p.groups, (buf, g) -> {
                        writeDesign(buf, g.design);
                        buf.writeVarInt(g.count).writeVarInt(g.loaded).writeVarInt(g.reserve);
                    });
                }, b -> new WeaponStatus(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readList(buf ->
                        new Group(readDesign(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()))));
        @Override public Type<WeaponStatus> type() { return TYPE; }
    }

    public record Sight(int group, net.minecraft.core.BlockPos rear, net.minecraft.core.Direction facing, int length) {}
    public record GunSights(int seat, java.util.List<Sight> mounts) implements CustomPacketPayload {
        public static final Type<GunSights> TYPE = new Type<>(id("flight_gun_sights"));
        static final StreamCodec<FriendlyByteBuf, GunSights> CODEC = StreamCodec.of((b,p) -> {
            b.writeVarInt(p.seat);
            b.writeCollection(p.mounts, (buf,m) -> {
                buf.writeVarInt(m.group);
                buf.writeBlockPos(m.rear);
                buf.writeEnum(m.facing);
                buf.writeVarInt(m.length);
            });
        }, b -> new GunSights(b.readVarInt(),b.readList(buf -> new Sight(buf.readVarInt(),buf.readBlockPos(),
                buf.readEnum(net.minecraft.core.Direction.class),buf.readVarInt()))));
        @Override public Type<GunSights> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.versioned("flight-gun-sights-v1").optional().playToClient(GunSights.TYPE,GunSights.CODEC,
                (value,context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.FlightHud.updateSights(value)));
        HandlingControls.register(registrar);
        CockpitConfiguration.register(registrar);
        BraceSync.register(registrar);
        AmmunitionDesignPackets.register(registrar);
        FleetContacts.register(registrar);
        AirScore.register(registrar);
        ArmorPainter.register(registrar);
        StressGoggles.register(registrar);
        WandPreview.register(registrar);
        registrar.versioned("flight-engine-v1").optional().playToServer(EngineToggle.TYPE, EngineToggle.CODEC,
                (value, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) FlightControl.toggleEngine(player, value.seat());
                }));
        CannonDesignPackets.register(registrar);
        VoxelDesignTable.register(registrar);
        var flight = registrar.versioned("4.0-flight-v6").optional();
        flight.playToServer(Input.TYPE, Input.CODEC,
                (value, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) FlightControl.input(player, value);
                }));
        flight.playToClient(Telemetry.TYPE, Telemetry.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.FlightHud.update(value)));
        FlightVisualPackets.register(registrar);
        CannonEffectPackets.register(registrar);
        var armament = registrar.versioned("4.0-flight-armament-v3").optional();
        armament.playToServer(WeaponControl.TYPE, WeaponControl.CODEC,
                (value, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) FlightControl.weaponInput(player, value);
                }));
        armament.playToClient(WeaponStatus.TYPE, WeaponStatus.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.FlightHud.updateWeapon(value)));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
