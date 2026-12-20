package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import java.util.BitSet;

public enum SkyPlantSites implements DensityFunction.SimpleFunction {
    INSTANCE;
    public static final MapCodec<SkyPlantSites> MAP_CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<SkyPlantSites> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    // Optional last two TSV fields identify the same resource slot in dev.271 worlds.
    public record SkyPad(int x, int z, String material, int previousX, int previousZ) {
        public boolean moved() { return x != previousX || z != previousZ; }

        static java.util.List<SkyPad> load() {
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                    java.util.Objects.requireNonNull(SkyPlantSites.class.getResourceAsStream("/moveearth/sky/plants.tsv")),
                    java.nio.charset.StandardCharsets.UTF_8))) {
                return reader.lines().map(line -> {
                    String[] fields = line.split("\t");
                    if (fields.length != 3 && fields.length != 5)
                        throw new IllegalArgumentException("Invalid sky plant row " + line);
                    int x = Integer.parseInt(fields[0]), z = Integer.parseInt(fields[1]);
                    return new SkyPad(x, z, fields[2],
                            fields.length == 5 ? Integer.parseInt(fields[3]) : x,
                            fields.length == 5 ? Integer.parseInt(fields[4]) : z);
                }).toList();
            } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        }
    }

    public static final java.util.List<SkyPad> ALL = SkyPad.load();
    private static final BitSet CLEARINGS = clearings();

    private static BitSet clearings() {
        var mask = new BitSet(1024 * 1024);
        for (var site : com.ruskserver.moveearth_addtional.vault.VaultSites.SITES)
            markClearing(mask, site.x, site.z);
        for (var pad : ALL) markClearing(mask, pad.x, pad.z);
        return mask;
    }

    private static void markClearing(BitSet mask, int chunkX, int chunkZ) {
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            int x = chunkX + dx + 512, z = chunkZ + dz + 512;
            if (x >= 0 && x < 1024 && z >= 0 && z < 1024) mask.set(z * 1024 + x);
        }
    }

    // Quart resolution matches the biome source. Keep a margin around the 3x3 working area.
    static class Fringe {
        static final BitSet CELLS = build();
        static BitSet build() {
            var cells = new BitSet(4096 * 4096);
            for (var site : com.ruskserver.moveearth_addtional.vault.VaultSites.SITES)
                mark(cells, site.x, site.z);
            for (var pad : SkyPad.load()) mark(cells, pad.x, pad.z);
            return cells;
        }

        static void mark(BitSet cells, int cx, int cz) {
            for (int i = -10; i < 10; i++) for (int j = -10; j < 10; j++) {
                int x = cx * 4 + 2 + i, z = cz * 4 + 2 + j;
                if (x < -2048 || z < -2048 || x >= 2048 || z >= 2048) continue;
                int dx = Math.max(0, Math.abs(i * 4 + 2) - 25);
                int dz = Math.max(0, Math.abs(j * 4 + 2) - 25);
                double margin = 10 + 4 * SkyTerrainNoise.sample(x, z, 4, 1709)
                        + 2 * SkyTerrainNoise.cellValue(x, z, 1711);
                if (dx * dx + dz * dz <= margin * margin)
                    cells.set((z + 2048) * 4096 + x + 2048);
            }
        }

        static boolean openBiome(int x, int z) {
            return x >= -2048 && z >= -2048 && x < 2048 && z < 2048
                    && CELLS.get((z + 2048) * 4096 + x + 2048);
        }
    }

    public double compute(FunctionContext context) {
        return isClearing(context.blockX(),context.blockZ()) ? 1 : -1;
    }

    static boolean isClearing(int worldX, int worldZ) {
        int x = (worldX >> 4) + 512, z = (worldZ >> 4) + 512;
        return x >= 0 && x < 1024 && z >= 0 && z < 1024 && CLEARINGS.get(z * 1024 + x);
    }

    public double minValue() { return -1; }
    public double maxValue() { return 1; }
    public KeyDispatchDataCodec<SkyPlantSites> codec() { return CODEC; }
}
