package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Native chunks store the blocks, block entities and ticks; this file stores the transform. */
final class LunarShipData extends SavedData {
    private static final String ID = "lunar_ship";
    private static final Factory<LunarShipData> FACTORY = new Factory<>(LunarShipData::new, LunarShipData::load);

    record SavedShip(int slot, UUID identity, Ship.Pose pose, LunarPhysics.Vec velocity,
                     LunarPhysics.Vec angularVelocity, boolean worldPhysics, AABB bounds) {
        AABB worldBounds() {
            return bounds == null ? pose.worldBounds(ShipyardCircuit.localBounds(slot)) : bounds;
        }
    }

    record Endpoint(UUID ship, LunarPhysics.Vec anchor, LunarPhysics.Vec axis) {}
    record Joint(UUID id, Endpoint first, Endpoint second) {
        boolean connects(UUID ship) {
            return first.ship().equals(ship) || second.ship().equals(ship);
        }
    }

    final DistantShips distant = new DistantShips();
    final Map<Integer,long[]> outlines = new LinkedHashMap<>();
    private final Map<UUID, Joint> joints = new LinkedHashMap<>();
    private final Map<Integer, SavedShip> ships = new LinkedHashMap<>();

    static LunarShipData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    List<SavedShip> ships() {
        return List.copyOf(ships.values());
    }

    SavedShip ship(int slot) {
        return ships.get(slot);
    }

    boolean contains(UUID identity) {
        return ship(identity) != null;
    }

    SavedShip ship(UUID identity) {
        for (SavedShip ship : ships.values()) {
            if (ship.identity().equals(identity)) return ship;
        }
        return null;
    }

    void setShip(int slot, SavedShip ship) {
        SavedShip previous = ship == null ? ships.remove(slot) : ships.put(slot, ship);
        if (ship==null || previous!=null && !previous.identity().equals(ship.identity())) outlines.remove(slot);
        if (ship == null && previous != null) joints.values().removeIf(joint -> joint.connects(previous.identity()));
        if (!Objects.equals(previous, ship)) setDirty();
    }

    Iterable<Joint> joints() {
        return joints.values();
    }

    boolean hasJoints() {
        return !joints.isEmpty();
    }

    void addJoint(Joint joint) {
        joints.put(joint.id(), joint);
        setDirty();
    }

    boolean removeJoint(UUID id) {
        if (joints.remove(id) == null) return false;
        setDirty();
        return true;
    }

    private static LunarShipData load(CompoundTag tag, HolderLookup.Provider lookup) {
        var result = new LunarShipData();
        if (tag.isEmpty()) return result;
        int version = tag.getInt("version");
        if (version == 1 || version == 2) {
            result.ships.put(0, readShip(tag, version, 0));
        } else if (version == 3) {
            var data = tag.getList("ships", Tag.TAG_COMPOUND);
            for (int i = 0; i < data.size(); i++) {
                var entry = data.getCompound(i);
                int slot = entry.getInt("slot");
                if (!ShipyardCircuit.isValidSlot(slot) || result.ships.containsKey(slot)) {
                    throw new IllegalArgumentException("Invalid Lunar ship slot " + slot);
                }
                result.ships.put(slot, readShip(entry, version, slot));
                var outline=entry.getLongArray("outline");
                if (outline.length>0 && outline.length<=ShipLayout.MAX_STATES) result.outlines.put(slot,outline);
            }
        } else {
            throw new IllegalArgumentException("Unrecognized Lunar ship save");
        }
        var data = tag.getList("joints", Tag.TAG_COMPOUND);
        for (int i = 0; i < data.size(); i++) {
            var entry = data.getCompound(i);
            if (!entry.hasUUID("id")) continue;
            try {
                var first = readEndpoint(entry.getCompound("first"));
                var second = readEndpoint(entry.getCompound("second"));
                if (!first.ship().equals(second.ship())) {
                    var id = entry.getUUID("id");
                    result.joints.putIfAbsent(id, new Joint(id, first, second));
                }
            } catch (IllegalArgumentException error) {
                org.slf4j.LoggerFactory.getLogger(LunarShipData.class).warn("Skipping invalid Lunar joint {}", entry.getUUID("id"), error);
            }
        }
        return result;
    }

    private static Endpoint readEndpoint(CompoundTag tag) {
        var anchor = readVector(tag, "");
        var axis = readVector(tag, "a");
        double length = axis.length();
        if (!tag.hasUUID("ship") || Math.abs(length - 1) > 1e-6) throw new IllegalArgumentException("Invalid Lunar joint endpoint");
        return new Endpoint(tag.getUUID("ship"), anchor, axis);
    }

    private static CompoundTag writeEndpoint(Endpoint endpoint) {
        var tag = new CompoundTag();
        tag.putUUID("ship", endpoint.ship());
        writeVector(tag, "", endpoint.anchor());
        writeVector(tag, "a", endpoint.axis());
        return tag;
    }

    private static SavedShip readShip(CompoundTag tag, int version, int slot) {
        if (!tag.hasUUID("identity")) throw new IllegalArgumentException("Missing Lunar ship identity");
        var rotation = version == 1
            ? LunarPhysics.Rotation.around(LunarPhysics.Y_AXIS, readDouble(tag, "yaw"))
            : new LunarPhysics.Rotation(readDouble(tag, "qw"), readVector(tag, "q")).normalized();
        var position = readVector(tag, "");
        var pose = new Ship.Pose(position.x(), position.y(), position.z(), rotation);
        var velocity = readVector(tag, "v");
        var spin = version == 1 ? new LunarPhysics.Vec(0, readDouble(tag, "yawRate"), 0) : readVector(tag, "w");
        AABB bounds = null;
        if (tag.contains("bounds", Tag.TAG_COMPOUND)) {
            var box = tag.getCompound("bounds");
            bounds = new AABB(readDouble(box, "minX"), readDouble(box, "minY"), readDouble(box, "minZ"),
                readDouble(box, "maxX"), readDouble(box, "maxY"), readDouble(box, "maxZ"));
        }
        return new SavedShip(slot, tag.getUUID("identity"), pose, velocity, spin, tag.getBoolean("worldPhysics"), bounds);
    }

    private static LunarPhysics.Vec readVector(CompoundTag tag, String prefix) {
        return new LunarPhysics.Vec(readDouble(tag, prefix + "x"), readDouble(tag, prefix + "y"),
            readDouble(tag, prefix + "z"));
    }

    private static void writeVector(CompoundTag tag, String prefix, LunarPhysics.Vec vector) {
        tag.putDouble(prefix + "x", vector.x());
        tag.putDouble(prefix + "y", vector.y());
        tag.putDouble(prefix + "z", vector.z());
    }

    private static double readDouble(CompoundTag tag, String key) {
        double value = tag.getDouble(key);
        if (!tag.contains(key, Tag.TAG_DOUBLE) || !Double.isFinite(value)) {
            throw new IllegalArgumentException("Invalid Lunar ship field: " + key);
        }
        return value;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        var entries = new ListTag();
        for (SavedShip ship : ships.values()) {
            var entry=writeShip(ship);
            var outline=outlines.get(ship.slot());
            if(outline!=null) entry.putLongArray("outline",outline);
            entries.add(entry);
        }
        tag.putInt("version", 3);
        tag.put("ships", entries);
        var links = new ListTag();
        for (Joint joint : joints.values()) {
            var entry = new CompoundTag();
            entry.putUUID("id", joint.id());
            entry.put("first", writeEndpoint(joint.first()));
            entry.put("second", writeEndpoint(joint.second()));
            links.add(entry);
        }
        tag.put("joints", links);
        return tag;
    }

    private static CompoundTag writeShip(SavedShip ship) {
        var tag = new CompoundTag();
        tag.putInt("slot", ship.slot());
        tag.putUUID("identity", ship.identity());
        var pose = ship.pose();
        writeVector(tag, "", new LunarPhysics.Vec(pose.x(), pose.y(), pose.z()));
        tag.putDouble("qw", pose.rotation().w());
        writeVector(tag, "q", pose.rotation().v());
        writeVector(tag, "v", ship.velocity());
        writeVector(tag, "w", ship.angularVelocity());
        tag.putBoolean("worldPhysics", ship.worldPhysics());
        if (ship.bounds() != null) {
            var bounds = ship.bounds();
            var box = new CompoundTag();
            box.putDouble("minX", bounds.minX); box.putDouble("minY", bounds.minY); box.putDouble("minZ", bounds.minZ);
            box.putDouble("maxX", bounds.maxX); box.putDouble("maxY", bounds.maxY); box.putDouble("maxZ", bounds.maxZ);
            tag.put("bounds", box);
        }
        return tag;
    }
}
