package com.ruskserver.moveearth_addtional.s2.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.EOFException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class WorldMapSavedRegionsTest {
    @TempDir Path directory;

    @Test
    void findsOnlySavedSlotsInTheBorderIncludingNegativeChunks() throws Exception {
        var header = ByteBuffer.allocate(4096);
        header.putInt((31 * 32 + 31) * 4, 0x201);
        header.putInt((31 * 32 + 30) * 4, 0x301);
        Files.write(directory.resolve("r.-1.-1.mca"), header.array());

        header = ByteBuffer.allocate(4096);
        header.putInt(0, 0x201);
        header.putInt(4, 0x301);
        header.putInt(32 * 4, 0x302);
        Files.write(directory.resolve("r.0.0.mca"), header.array());
        Files.write(directory.resolve("r.17.17.mca"), header.array());
        Files.write(directory.resolve("r.0.0.ignored.mca"), header.array());

        var border = WorldMapSavedRegions.Bounds.forBorder(-15.75, -16, 16, 0.5);
        var regions = WorldMapSavedRegions.find(directory, border);
        assertEquals(2, regions.size());
        for (var region : regions) {
            var expected = region.x() == -1 ? new WorldMapSavedRegions.Chunk(-1, -1)
                    : new WorldMapSavedRegions.Chunk(0, 0);
            assertEquals(List.of(expected), region.chunks(border));
        }
    }

    @Test
    void skipsAnEmptyDimensionAndReportsTruncatedHeaders() throws Exception {
        var border = WorldMapSavedRegions.Bounds.forBorder(-100, -100, 100, 100);
        assertTrue(WorldMapSavedRegions.find(directory.resolve("absent"), border).isEmpty());
        Files.write(directory.resolve("r.0.0.mca"), new byte[20]);
        var region = WorldMapSavedRegions.find(directory, border).getFirst();
        assertThrows(EOFException.class, () -> region.chunks(border));
    }
}
