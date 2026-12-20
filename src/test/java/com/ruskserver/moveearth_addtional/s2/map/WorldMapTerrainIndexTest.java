package com.ruskserver.moveearth_addtional.s2.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

final class WorldMapTerrainIndexTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    @TempDir Path directory;

    @Test
    void sparseSlotsAndDimensionsPersistAcrossRestart() throws Exception {
        int[] pixels = new int[256];
        Arrays.fill(pixels, 0xFF366943);
        pixels[255] = 0xFF404040;
        try (var index = new WorldMapTerrainIndex(directory)) {
            assertEquals(0, index.color(OVERWORLD, -1, -1));
            index.write(OVERWORLD, -1, -1, pixels);
            assertEquals(0xFF404040, index.color(OVERWORLD, -1, -1));
        }
        try (var index = new WorldMapTerrainIndex(directory)) {
            assertTrue(index.hasChunk(OVERWORLD, -1, -1));
            assertEquals(0xFF366943, index.color(OVERWORLD, -16, -16));
            assertEquals(0xFF404040, index.color(OVERWORLD, -1, -1));
            assertFalse(index.hasChunk(OVERWORLD, -2, -1));
            assertEquals(0, index.color(NETHER, -1, -1));
        }
    }

    @Test
    void updatedChunkReplacesPreviouslySampledColors() throws Exception {
        int[] first = new int[256];
        Arrays.fill(first, 0xFF366943);
        int[] second = first.clone();
        second[0] = 0xFFB2AEAA;
        try (var index = new WorldMapTerrainIndex(directory)) {
            index.write(OVERWORLD, 32, 0, first);
            assertEquals(0xFF366943, index.color(OVERWORLD, 512, 0));
            index.write(OVERWORLD, 32, 0, second);
            assertEquals(0xFFB2AEAA, index.color(OVERWORLD, 512, 0));
        }
        try (var index = new WorldMapTerrainIndex(directory)) {
            assertEquals(0xFFB2AEAA, index.color(OVERWORLD, 512, 0));
            assertEquals(0xFF366943, index.color(OVERWORLD, 513, 0));
        }
    }
}
