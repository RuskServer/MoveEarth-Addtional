package com.ruskserver.lunar.client;

import com.ruskserver.lunar.network.ShipPackets;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;

public final class ShipVehiclesClient {
    private static final Map<Integer, Integer> SLOTS = new HashMap<>();
    private static final Map<Integer, AbstractMinecart> MIRRORS = new HashMap<>();

    private ShipVehiclesClient() {}

    public static boolean isMirror(AbstractMinecart cart) {
        return cart.level().isClientSide && MIRRORS.get(cart.getId()) == cart;
    }

    static void clear() {
        for (var cart : MIRRORS.values()) remove(cart);
        MIRRORS.clear();
        SLOTS.clear();
    }

    static void apply(ClientLevel level, List<ShipPackets.Frame> frames) {
        if (frames.isEmpty()) return;
        var updated = new HashSet<Integer>();
        var present = new HashSet<Integer>();
        for (var frame : frames) {
            updated.add(frame.slot());
            if (frame.sameWorld() && frame.pose() != null && level != null) update(level, frame, present);
        }
        MIRRORS.values().removeIf(cart -> {
            if (!updated.contains(SLOTS.get(cart.getId())) || present.contains(cart.getId())) return false;
            SLOTS.remove(cart.getId());
            remove(cart);
            return true;
        });
    }

    private static void update(ClientLevel level, ShipPackets.Frame frame, HashSet<Integer> present) {
        for (var state : frame.effects().carts()) {
            present.add(state.id());
            SLOTS.put(state.id(), frame.slot());
            var cart = MIRRORS.get(state.id());
            if (cart == null || !cart.isAlive() || level.getEntity(state.id()) != cart || !cart.getUUID().equals(state.uuid())) {
                Entity nativeEntity = level.getEntity(state.id());
                if (nativeEntity != null && nativeEntity != cart) continue;
                var type = BuiltInRegistries.ENTITY_TYPE.byId(state.type());
                if (type == null || !(type.create(level) instanceof AbstractMinecart created)) continue;
                cart = created;
                cart.setId(state.id());
                cart.setUUID(state.uuid());
                MIRRORS.put(state.id(), cart);
                level.addEntity(cart);
            }
            Vec3 local = state.local();
            Vec3 visible = frame.pose().toWorld(local.x, local.y, local.z);
            cart.moveTo(visible, state.yaw() - (float) Math.toDegrees(frame.pose().yaw()), state.pitch());
            // Keep the vanilla passenger relationship in the visible client world.
            Entity rider = state.rider() < 0 ? null : level.getEntity(state.rider());
            if (cart.getFirstPassenger() != rider) {
                cart.ejectPassengers();
                if (rider != null) rider.startRiding(cart, true);
            }
        }
    }

    private static void remove(AbstractMinecart cart) {
        if (cart.level() instanceof ClientLevel level && level.getEntity(cart.getId()) == cart) {
            level.removeEntity(cart.getId(), Entity.RemovalReason.DISCARDED);
        }
    }
}
