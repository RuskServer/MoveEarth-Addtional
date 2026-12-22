package com.ruskserver.moveearth_addtional.s2.map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Vanilla 1.21.1 top texture averages and biome colormap samples, without client dependencies. */
final class WorldMapPalette {
    private static final Map<String,Integer> COLORS = load();
    private static final Map<Block,Integer> BASE = new ConcurrentHashMap<>();

    private static Map<String,Integer> load() {
        var colors = new HashMap<String,Integer>();
        try (var in = WorldMapPalette.class.getResourceAsStream("/data/moveearth_addtional/map-colors.txt")) {
            if (in == null) return Map.of();
            var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line=reader.readLine())!=null;) {
                int sep=line.indexOf(' ');
                colors.put(line.substring(0,sep), Integer.parseInt(line.substring(sep+1),16));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(colors);
    }

    static int color(BlockState state, int fallback, java.util.function.Supplier<String> biome) {
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS))
            return COLORS.getOrDefault("grass."+biome.get(),fallback);
        if (state.is(Blocks.SPRUCE_LEAVES)) return 0x40664a;
        if (state.is(Blocks.BIRCH_LEAVES)) return 0x80a755;
        if (state.getBlock() instanceof LeavesBlock && !state.is(Blocks.CHERRY_LEAVES)
                && !state.is(Blocks.AZALEA_LEAVES) && !state.is(Blocks.FLOWERING_AZALEA_LEAVES))
            return COLORS.getOrDefault("foliage."+biome.get(),fallback);
        int rgb=BASE.computeIfAbsent(state.getBlock(),b ->
                COLORS.getOrDefault(BuiltInRegistries.BLOCK.getKey(b).toString(),-1));
        return rgb<0 ? fallback : rgb;
    }
}
