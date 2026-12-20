package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class FlightBurnData extends SavedData {
    record Burn(Direction exhaust, int ticks) {}

    static final class Hull {
        final Map<BlockPos, Burn> burns = new HashMap<>();
        private Map<BlockPos, BlockState> layout;
        private List<FlightBoosters.Engine> engines;

        List<FlightBoosters.Engine> engines(Map<BlockPos, BlockState> blocks) {
            if (layout != blocks) {
                layout = blocks;
                engines = FlightBoosters.scan(blocks);
            }
            return engines;
        }
    }

    private static final Factory<FlightBurnData> FACTORY = new Factory<>(FlightBurnData::new, FlightBurnData::load, null);
    private final Map<UUID, Hull> active = new HashMap<>();

    static FlightBurnData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "moveearth_flight_booster_burns");
    }

    Hull hull(UUID ship) { return active.get(ship); }

    void update(UUID ship, Hull hull) {
        if (hull.burns.isEmpty()) active.remove(ship);
        else active.put(ship, hull);
        setDirty();
    }

    private static FlightBurnData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FlightBurnData();
        for (Tag entry : tag.getList("Burns", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) entry;
            int ticks = Math.clamp(saved.getInt("Ticks"), 0, FlightBoosters.MAX_BURN_TICKS);
            if (!saved.hasUUID("Ship") || ticks == 0) continue;
            var hull = data.active.computeIfAbsent(saved.getUUID("Ship"), id -> new Hull());
            if (hull.burns.size() < FlightBoosters.MAX_ENGINES)
                hull.burns.put(BlockPos.of(saved.getLong("Cell")), new Burn(Direction.from3DDataValue(saved.getByte("Exhaust")), ticks));
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var saved = new ListTag();
        active.forEach((ship, hull) -> hull.burns.forEach((cell, burn) -> {
            var entry = new CompoundTag();
            entry.putUUID("Ship", ship);
            entry.putLong("Cell", cell.asLong());
            entry.putByte("Exhaust", (byte) burn.exhaust().get3DDataValue());
            entry.putInt("Ticks", burn.ticks());
            saved.add(entry);
        }));
        tag.put("Burns", saved);
        return tag;
    }
}
