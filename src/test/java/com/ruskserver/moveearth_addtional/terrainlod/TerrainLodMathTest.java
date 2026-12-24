package com.ruskserver.moveearth_addtional.terrainlod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class TerrainLodMathTest {
    @Test
    void regionKeyRoundTripsWithNegatives() {
        for (int cellX : new int[] {0, 1, 31, 32, -1, -32, -33, 1000000}) {
            for (int cellZ : new int[] {0, 5, -7, 64, -64}) {
                long key = TerrainLodMath.regionKey(cellX, cellZ);
                assertEquals(Math.floorDiv(cellX, TerrainLodMath.REGION_CELLS), TerrainLodMath.regionX(key));
                assertEquals(Math.floorDiv(cellZ, TerrainLodMath.REGION_CELLS), TerrainLodMath.regionZ(key));
            }
        }
    }

    @Test
    void regionIndexIsLocalAndInRange() {
        for (int cellX = -70; cellX < 70; cellX++) {
            for (int cellZ = -70; cellZ < 70; cellZ++) {
                int index = TerrainLodMath.regionIndex(cellX, cellZ);
                assertEquals(Math.floorMod(cellX, TerrainLodMath.REGION_CELLS)
                        + Math.floorMod(cellZ, TerrainLodMath.REGION_CELLS) * TerrainLodMath.REGION_CELLS, index);
            }
        }
    }

    @Test
    void distinctRegionsHaveDistinctKeys() {
        assertNotEquals(TerrainLodMath.regionKey(0, 0), TerrainLodMath.regionKey(32, 0));
        assertNotEquals(TerrainLodMath.regionKey(0, 0), TerrainLodMath.regionKey(0, -32));
    }

    @Test
    void cellKeyPacksBothCoordinates() {
        assertNotEquals(TerrainLodMath.cellKey(1, 2), TerrainLodMath.cellKey(2, 1));
        assertEquals(TerrainLodMath.cellKey(-3, 7), TerrainLodMath.cellKey(-3, 7));
    }
}
