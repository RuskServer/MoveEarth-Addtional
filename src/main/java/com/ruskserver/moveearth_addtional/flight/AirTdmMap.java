package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.*;
import java.util.zip.GZIPInputStream;

/** Halo Strait. The voxel runs are ordered by chunk, including empty columns of airspace. */
final class AirTdmMap extends SavedData {
    static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "air_tdm"));
    static final String RESOURCE = "/data/moveearth_addtional/air_tdm/halo.bin.gz";
    static final int SIZE = 32 * 32;
    private static final Block[] PALETTE = {Blocks.AIR, Blocks.DEEPSLATE, Blocks.TUFF, Blocks.STONE,
            Blocks.ANDESITE, Blocks.DIRT, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.GREEN_TERRACOTTA,
            Blocks.POLISHED_DEEPSLATE, Blocks.BLACKSTONE, Blocks.SMOOTH_STONE, Blocks.ORANGE_CONCRETE,
            Blocks.WHITE_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.RED_CONCRETE, Blocks.SPRUCE_LOG,
            Blocks.GREEN_CONCRETE, Blocks.GREEN_TERRACOTTA, Blocks.MOSS_BLOCK, Blocks.SEA_LANTERN,
            Blocks.SHROOMLIGHT, Blocks.CUT_COPPER};
    private boolean ready;
    private int cursor;
    private int pendingRun;
    private DataInputStream source;

    static AirTdmMap get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(AirTdmMap::new, (tag, registry) -> {
            var data = new AirTdmMap();
            data.ready = tag.getBoolean("Ready");
            return data;
        }, null), "halo_strait_1");
    }

    boolean ready() { return ready; }
    boolean generating() { return source != null; }
    int percent() { return ready ? 100 : 100 * cursor / SIZE; }

    void begin() throws IOException {
        if (ready || generating()) return;
        InputStream in = AirTdmMap.class.getResourceAsStream(RESOURCE);
        if (in == null) throw new FileNotFoundException(RESOURCE);
        source = new DataInputStream(new BufferedInputStream(new GZIPInputStream(in)));
        cursor = 0;
        pendingRun = 0;
    }

    void close() {
        if (source != null) {
            try { source.close(); } catch (IOException ignored) {}
            source = null;
        }
    }

    void tick(ServerLevel level) throws IOException {
        if (source == null) return;
        long until = System.nanoTime() + 6_000_000;
        var pos = new BlockPos.MutableBlockPos();
        do {
            int cx = cursor / 32 - 16, cz = cursor % 32 - 16;
            int run = pendingRun == 0 ? source.readInt() : pendingRun;
            pendingRun = 0;
            if (run != 0) {
                var chunk = level.getChunk(cx, cz);
                int runs = 0;
                do {
                    int x = (cx << 4) + (run >>> 28), z = (cz << 4) + ((run >>> 24) & 15);
                    var state = PALETTE[run & 255].defaultBlockState();
                    for (int y = (run >>> 16) & 255; y < ((run >>> 8) & 255); y++)
                        chunk.setBlockState(pos.set(x, y + 32, z), state, false);
                    run = source.readInt();
                    if (run != 0 && (++runs & 127) == 0 && System.nanoTime() >= until) {
                        pendingRun = run;
                        return;
                    }
                } while (run != 0);
            }
            cursor++;
        } while (cursor < SIZE && System.nanoTime() < until);
        if (cursor == SIZE) {
            if (source.read() != -1) throw new IOException("Trailing data in Halo Strait");
            close();
            ready = true;
            setDirty();
        }
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registry) {
        tag.putBoolean("Ready", ready);
        return tag;
    }
}
