package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

public final class CockpitConfiguration {
    private record Edit(WeakReference<FlightFuel> target, int token, long expires, CockpitSettings initial) {}
    private static final WeakHashMap<ServerPlayer, Edit> edits = new WeakHashMap<>();

    public record Message(int token, int bits, int status) implements CustomPacketPayload {
        static final Type<Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "flight_settings"));
        static final StreamCodec<FriendlyByteBuf, Message> CODEC = StreamCodec.of(
                (b,m) -> b.writeInt(m.token).writeInt(m.bits).writeByte(m.status),
                b -> new Message(b.readInt(), b.readInt(), b.readUnsignedByte()));
        @Override public Type<Message> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        var network = registrar.versioned("flight-settings-v1").optional();
        network.playBidirectional(Message.TYPE, Message.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) save(player, msg);
            else com.ruskserver.moveearth_addtional.client.flight.CockpitScreen.receive(msg);
        }));
    }

    private static boolean editable(ServerPlayer player, FlightFuel tank) {
        var level = player.serverLevel();
        return tank != null && !tank.isRemoved() && tank.getLevel() == level && !player.isPassenger()
                && level.hasChunkAt(tank.getBlockPos()) && level.getBlockEntity(tank.getBlockPos()) == tank
                && !FlightControl.occupied(level, tank.getBlockPos())
                && (FlightControl.canFuel(player, tank.getBlockPos()) || (player.isCreative() && player.hasPermissions(2)
                && !VehicleSpace.isOnVehicle(level, tank.getBlockPos()) && player.canInteractWithBlock(tank.getBlockPos(), 0)
                && !level.dimension().equals(com.ruskserver.moveearth_addtional.shipyard.ShipyardService.DESIGN)));
    }

    static void open(ServerPlayer player, BlockPos pos) {
        if (!player.connection.hasChannel(Message.TYPE)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("flight.moveearth_addtional.update")));
            return;
        }
        if (!(player.serverLevel().getBlockEntity(pos) instanceof FlightFuel tank) || !editable(player, tank)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("flight.moveearth_addtional.config.denied")));
            return;
        }
        int token = player.getRandom().nextInt();
        edits.put(player, new Edit(new WeakReference<>(tank), token, player.serverLevel().getGameTime()+2400, tank.settings()));
        PacketDistributor.sendToPlayer(player, new Message(token, tank.settings().encode(), 0));
    }

    private static void save(ServerPlayer player, Message msg) {
        var edit = edits.get(player);
        if (edit == null || edit.token != msg.token || msg.status != 0) return;
        var tank = edit.target.get();
        boolean ok = (msg.bits & ~511) == 0 && player.serverLevel().getGameTime() <= edit.expires
                && editable(player, tank) && tank.settings().equals(edit.initial);
        if (ok) tank.configure(CockpitSettings.decode(msg.bits));
        edits.remove(player);
        PacketDistributor.sendToPlayer(player, new Message(msg.token, msg.bits, ok ? 1 : 2));
    }
}
