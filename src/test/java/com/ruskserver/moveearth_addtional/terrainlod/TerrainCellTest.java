package com.ruskserver.moveearth_addtional.terrainlod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerrainCellTest {
    @Test
    void packUnpackRoundTrip() {
        long packed = TerrainCell.pack((short) 64, false, 100, 110, 120);
        assertTrue(TerrainCell.present(packed));
        TerrainCell cell = TerrainCell.unpack(packed);
        assertEquals(64, cell.height());
        assertFalse(cell.water());
        assertEquals(100, cell.r());
        assertEquals(110, cell.g());
        assertEquals(120, cell.b());
    }

    @Test
    void negativeHeightAndWaterSurviveRoundTrip() {
        long packed = TerrainCell.pack((short) -60, true, 1, 2, 3);
        TerrainCell cell = TerrainCell.unpack(packed);
        assertEquals(-60, cell.height());
        assertTrue(cell.water());
        assertEquals(1, cell.r());
        assertEquals(2, cell.g());
        assertEquals(3, cell.b());
    }

    @Test
    void zeroIsAbsent() {
        assertFalse(TerrainCell.present(0L));
    }

    @Test
    void heightAtExtremes() {
        assertEquals(Short.MAX_VALUE, TerrainCell.unpack(TerrainCell.pack(Short.MAX_VALUE, false, 0, 0, 0)).height());
        assertEquals(Short.MIN_VALUE, TerrainCell.unpack(TerrainCell.pack(Short.MIN_VALUE, false, 0, 0, 0)).height());
    }
}
