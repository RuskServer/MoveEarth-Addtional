package com.ruskserver.moveearth_addtional.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkyRegionAtlasTest {
    @Test
    void publicIdsMatchTheFiveProvinces() {
        assertEquals(1, SkyRegionAtlas.regionAt(-5500, -4200));
        assertEquals(2, SkyRegionAtlas.regionAt(0, -5500));
        assertEquals(3, SkyRegionAtlas.regionAt(0, 0));
        assertEquals(4, SkyRegionAtlas.regionAt(2500, 3000));
        assertEquals(5, SkyRegionAtlas.regionAt(-5000, 6000));
    }

    @Test
    void atlasUsesChunkCoordinatesIncludingNegativeEdges() {
        assertEquals(5, SkyRegionAtlas.regionAt(-8192, 0));
        assertEquals(3, SkyRegionAtlas.regionAt(8191, 0));
        assertEquals(SkyRegionAtlas.regionAtChunk(-1, -1), SkyRegionAtlas.regionAt(-1, -1));
        assertEquals(0, SkyRegionAtlas.regionAt(-8193, 0));
        assertEquals(0, SkyRegionAtlas.regionAt(0, 8192));
    }
}
