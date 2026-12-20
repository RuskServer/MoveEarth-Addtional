package com.ruskserver.moveearth_addtional.s2.vehicle;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.client.ClientPacketHandler;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.network.s2c.vehicle.S2C_OpenVehicleCoreScreenPacket;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

public final class VehicleNamePackets {
    private VehicleNamePackets() {}

    public record Open(S2C_OpenVehicleCoreScreenPacket status, UUID vehicle, String name, boolean editable)
            implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(id("open_named_vehicle_core"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, value) -> {
            S2C_OpenVehicleCoreScreenPacket.STREAM_CODEC.encode(buf, value.status);
            buf.writeUUID(value.vehicle).writeUtf(value.name, VehicleSavedData.MAX_NAME).writeBoolean(value.editable);
        }, buf -> new Open(S2C_OpenVehicleCoreScreenPacket.STREAM_CODEC.decode(buf), buf.readUUID(),
                buf.readUtf(VehicleSavedData.MAX_NAME), buf.readBoolean()));
        @Override public Type<Open> type() { return TYPE; }
    }

    public record Rename(UUID vehicle, String name) implements CustomPacketPayload {
        public static final Type<Rename> TYPE = new Type<>(id("rename_vehicle_core"));
        private static final StreamCodec<FriendlyByteBuf, Rename> CODEC = StreamCodec.of(
                (buf, value) -> buf.writeUUID(value.vehicle).writeUtf(value.name, VehicleSavedData.MAX_NAME),
                buf -> new Rename(buf.readUUID(), buf.readUtf(VehicleSavedData.MAX_NAME)));
        @Override public Type<Rename> type() { return TYPE; }
    }

    public record Renamed(UUID vehicle, String name) implements CustomPacketPayload {
        public static final Type<Renamed> TYPE = new Type<>(id("vehicle_core_renamed"));
        private static final StreamCodec<FriendlyByteBuf, Renamed> CODEC = StreamCodec.of(
                (buf, value) -> buf.writeUUID(value.vehicle).writeUtf(value.name, VehicleSavedData.MAX_NAME),
                buf -> new Renamed(buf.readUUID(), buf.readUtf(VehicleSavedData.MAX_NAME)));
        @Override public Type<Renamed> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        var names = registrar.versioned("4.0-vehicle-names-v1").optional();
        names.playToClient(Open.TYPE, Open.CODEC, (packet, context) ->
                context.enqueueWork(() -> ClientPacketHandler.handleNamedVehicleCore(packet)));
        names.playToClient(Renamed.TYPE, Renamed.CODEC, (packet, context) ->
                context.enqueueWork(() -> ClientPacketHandler.handleVehicleRenamed(packet)));
        names.playToServer(Rename.TYPE, Rename.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) rename(player, packet);
        }));
    }

    public static void open(ServerPlayer player, VehicleSavedData.VehicleRecord vehicle,
                            S2C_OpenVehicleCoreScreenPacket status) {
        if (player.connection.hasChannel(Open.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Open(status, vehicle.id(), vehicle.name(), canRename(player, vehicle)));
        } else {
            PacketDistributor.sendToPlayer(player, status);
        }
    }

    private static boolean canRename(ServerPlayer player, VehicleSavedData.VehicleRecord vehicle) {
        var nations = NationSavedData.get(player.server);
        return !player.isSpectator() && player.isAlive()
                && nations.nationIdFor(player.getUUID()).filter(vehicle.nationId()::equals).isPresent()
                && nations.can(player.getUUID(), S2Permission.MANAGE_REINFORCEMENT);
    }

    private static void rename(ServerPlayer player, Rename request) {
        var data = VehicleSavedData.get(player.server);
        var vehicle = data.vehicle(request.vehicle()).orElse(null);
        if (!player.connection.hasChannel(Renamed.TYPE)) return;
        var level = player.serverLevel();
        double range = player.blockInteractionRange() + 1;
        if (vehicle == null || !canRename(player, vehicle) || !vehicle.dimension().equals(level.dimension().location())
                || !level.hasChunkAt(vehicle.corePos())
                || !(level.getBlockEntity(vehicle.corePos()) instanceof VehicleCoreBlockEntity core)
                || !vehicle.id().equals(core.vehicleId())
                || VehicleSpace.worldPosition(level, player.getEyePosition())
                        .distanceToSqr(VehicleSpace.worldPosition(level, Vec3.atCenterOf(vehicle.corePos())))
                        > range * range) {
            player.sendSystemMessage(MoveEarthMessage.error(nameText("rename_denied")));
            return;
        }
        if (!data.rename(request.vehicle(), request.name())) {
            player.sendSystemMessage(MoveEarthMessage.error(nameText("name_invalid")));
            return;
        }
        player.sendSystemMessage(MoveEarthMessage.success(nameText("name_saved")));
        PacketDistributor.sendToPlayer(player, new Renamed(request.vehicle(), data.vehicle(request.vehicle()).orElseThrow().name()));
    }

    private static Component nameText(String key) {
        return Component.translatable("screen.moveearth_addtional.vehicle_core." + key);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
