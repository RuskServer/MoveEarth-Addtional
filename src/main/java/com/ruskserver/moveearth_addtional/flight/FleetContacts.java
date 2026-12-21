package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.*;

public record FleetContacts(int seat, List<Contact> contacts) implements CustomPacketPayload {
    public enum Side { OWN, ALLY, HOSTILE }
    public record Contact(UUID hull, Vec3 center, Side side, String name) {}
    private record Owner(UUID nation, String name) {}
    static final int LIMIT = 128;
    static final Type<FleetContacts> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "fleet_contacts"));
    static final StreamCodec<FriendlyByteBuf, FleetContacts> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.seat);
        b.writeCollection(p.contacts, (buf, c) -> {
            buf.writeUUID(c.hull);
            buf.writeVec3(c.center);
            buf.writeEnum(c.side);
            buf.writeUtf(c.name, VehicleSavedData.MAX_NAME);
        });
    }, b -> new FleetContacts(b.readVarInt(), b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, LIMIT),
            buf -> new Contact(buf.readUUID(), buf.readVec3(), buf.readEnum(Side.class), buf.readUtf(VehicleSavedData.MAX_NAME)))));

    @Override public Type<FleetContacts> type() { return TYPE; }

    static void register(PayloadRegistrar registrar) {
        registrar.versioned("fleet-hud-v1").optional().playToClient(TYPE, CODEC, (packet, ctx) ->
                ctx.enqueueWork(() -> com.ruskserver.moveearth_addtional.client.flight.FlightHud.updateContacts(packet)));
    }

    static boolean visible(UUID own, UUID hull, Vec3 pilot, Vec3 center) {
        return center != null && !hull.equals(own) && pilot.distanceToSqr(center) <= 300 * 300;
    }

    static Side identify(UUID viewer, UUID owner, UUID opponent, NationSavedData.DiplomacyRelation relation) {
        if (owner == null) return null;
        if (owner.equals(viewer)) return Side.OWN;
        if (owner.equals(opponent)) return Side.HOSTILE;
        return switch (relation) {
            case ALLIED -> Side.ALLY;
            case HOSTILE -> Side.HOSTILE;
            default -> null;
        };
    }

    static void broadcast(ServerLevel level) {
        if (level.players().isEmpty()) return;
        var enemies = IslandSiegeBattle.opponents(level);
        var nations = NationSavedData.get(level.getServer());
        var viewers = level.players().stream().filter(p -> !p.isSpectator()
                && (p.getVehicle() instanceof FlightSeat || p.isCreative() || !enemies.isEmpty())
                && p.connection.hasChannel(TYPE)
                && nations.nationIdFor(p.getUUID()).filter(n -> p.getVehicle() instanceof FlightSeat
                        || p.isCreative() || enemies.containsKey(n)).isPresent()).toList();
        if (viewers.isEmpty()) return;
        var owners = new HashMap<UUID, Owner>();
        for (var v : VehicleSavedData.get(level.getServer()).all()) {
            if (v.subLevelId() != null && v.dimension().equals(level.dimension().location()) && v.health() > 0)
                owners.put(v.subLevelId(), new Owner(v.nationId(), v.name()));
        }
        // A crewed hull without a registered vehicle core inherits its pilot's affiliation.
        for (var p : level.players()) {
            if (p.getVehicle() instanceof FlightSeat s && s.ship != null)
                nations.nationIdFor(p.getUUID()).ifPresent(id -> owners.putIfAbsent(s.ship, new Owner(id, "")));
        }
        var centers = LunarShips.hullCenters(level);
        for (var p : viewers) {
            var seat = p.getVehicle() instanceof FlightSeat s ? s : null;
            var nation = nations.nationIdFor(p.getUUID()).orElse(null);
            var origin = seat == null ? VehicleSpace.worldPosition(p) : seat.position();
            var rows = new ArrayList<Contact>();
            if (nation != null) owners.forEach((id, owner) -> {
                var center = centers.get(id);
                if (!visible(seat == null ? null : seat.ship, id, origin, center)) return;
                Side side = identify(nation, owner.nation, enemies.get(nation), nations.relation(nation, owner.nation));
                if (side != null) rows.add(new Contact(id, center, side, side == Side.HOSTILE ? "" : owner.name));
            });
            rows.sort(Comparator.comparingDouble(c -> origin.distanceToSqr(c.center)));
            PacketDistributor.sendToPlayer(p, new FleetContacts(seat == null ? -1 : seat.getId(), rows.subList(0, Math.min(rows.size(), LIMIT))));
        }
    }
}
