package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapTerrain;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.terrain.CapitalTransit;
import com.ruskserver.moveearth_addtional.terrain.SkyCapitalIsland;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Persist deadlines with the footprint. Re-scan from the beginning on restart. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class CapitalExpiry {
    static final long GRACE = 2L * (ServerSchedule.CLOSE_HOUR - ServerSchedule.OPEN_HOUR) * 3600 * 20;
    private final Map<Long, Job> pending = new LinkedHashMap<>();
    private final Set<Long> reserved = new HashSet<>();

    private static final class Job {
        final UUID nation;
        final long due;
        final ChunkPos center;
        final int mask;
        final List<ChunkPos> chunks = new ArrayList<>();
        int age, index, cursor;
        Job(UUID nation, long due, long center, int mask) {
            this.nation = nation;
            this.due = due;
            this.center = new ChunkPos(center);
            this.mask = mask;
            SkyCapitalIsland.visitFootprint(this.center, mask, chunks::add);
        }
        BlockPos anchor() { if (mask == SkyCapitalIsland.RESERVED) return new BlockPos(center.getMinBlockX(),111,center.getMinBlockZ()); return new BlockPos(center.getMinBlockX()+8,111,center.getMinBlockZ()+8); }
    }

    boolean reserved(ChunkPos chunk) { return reserved.contains(chunk.toLong()); }

    void schedule(long center, int mask, UUID nation, MinecraftServer server) {
        add(new Job(nation, OpenTimeService.now(server) + GRACE, center, mask));
    }

    private void add(Job job) {
        if (job.due < GRACE || (job.mask & SkyCapitalIsland.footprintBit(0,0)) == 0
                || (job.mask != SkyCapitalIsland.RESERVED && (job.mask >>> 25) != 0) || !SkyCapitalIsland.isGeneratedCenter(job.anchor())
                || job.chunks.stream().anyMatch(this::reserved)) return;
        pending.put(job.center.toLong(), job);
        job.chunks.forEach(c -> reserved.add(c.toLong()));
    }

    void save(CompoundTag root) {
        ListTag list = new ListTag();
        for (Job job : pending.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("Nation", job.nation);
            row.putLong("Due", job.due);
            row.putLong("Center", job.center.toLong());
            row.putInt("Mask", job.mask);
            list.add(row);
        }
        root.put("CapitalExpiry", list);
    }

    void load(CompoundTag root, TerritorySavedData data) {
        for (var entry : root.getList("CapitalExpiry", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)entry;
            long center = row.getLong("Center");
            int mask = row.getInt("Mask");
            if (row.hasUUID("Nation") && row.contains("Center", Tag.TAG_LONG) && data.validFootprint(center,mask))
                add(new Job(row.getUUID("Nation"),row.getLong("Due"),center,mask));
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var data = TerritorySavedData.get(server);
        if (data.expiry.pending.isEmpty() || !OpenTimeService.isOpen(server)
                || !SkyIslandDensity.isSky(server.overworld())) return;
        data.expiry.run(server.overworld(), data);
    }

    private void run(ServerLevel level, TerritorySavedData data) {
        long now = OpenTimeService.now(level.getServer());
        var it = pending.values().iterator();
        while (it.hasNext()) {
            Job job = it.next();
            if (now < job.due) continue;
            if (!data.validFootprint(job.center.toLong(),job.mask)
                    || NationSavedData.get(level.getServer()).nation(job.nation).isPresent()
                    || job.chunks.stream().anyMatch(c -> data.claimedOnly(level.dimension().location(),c))) {
                Moveearth_addtional.LOGGER.warn("Cancelled unsafe capital removal at {}",job.center);
            } else {
                if (job.age == 0) CapitalTransit.departure(level,job.anchor());
                if (job.age++ < CapitalTransit.DEPARTURE_TICK || !clearBatch(level,job)) return;
                data.forgetIsland(job.center,job.mask);
                Moveearth_addtional.LOGGER.info("Retired capital island at {} for {}",job.center,job.nation);
            }
            it.remove();
            job.chunks.forEach(c -> reserved.remove(c.toLong()));
            data.setDirty();
            return;
        }
    }

    // One chunk at a time, top down. Avoid neighbor cascades and ordinary container drops.
    private static boolean clearBatch(ServerLevel level, Job job) {
        long deadline = System.nanoTime() + 4_000_000L;
        var pos = job.chunks.get(job.index);
        var chunk = level.getChunk(pos.x,pos.z);
        var block = new BlockPos.MutableBlockPos();
        int changed = 0;
        while (job.cursor < level.getHeight() * 256) {
            int i = job.cursor++;
            int y = level.getMaxBuildHeight()-1-(i >> 8);
            if (chunk.getSection(level.getSectionIndex(y)).hasOnlyAir()) {
                job.cursor = (i | 4095)+1;
                continue;
            }
            block.set(pos.getMinBlockX()+(i&15),y,pos.getMinBlockZ()+((i>>4)&15));
            if (chunk.getBlockState(block).isAir()) continue;
            if (chunk.getBlockEntity(block) instanceof Clearable inventory) inventory.clearContent();
            level.setBlock(block,Blocks.AIR.defaultBlockState(),2|16|32);
            if (++changed >= 4096 || ((changed & 63)==0 && System.nanoTime() >= deadline)) return false;
        }
        WorldMapTerrain.chunkChanged(level,chunk);
        job.cursor = 0;
        return ++job.index == job.chunks.size();
    }
}
