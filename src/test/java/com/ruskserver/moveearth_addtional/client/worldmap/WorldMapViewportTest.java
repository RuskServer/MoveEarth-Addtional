package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.Tile;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapGeometry.Point;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class WorldMapViewportTest {
    @Test
    void convertsNegativeChunksWithoutTruncatingAtOrigin() {
        var view = new WorldMapViewport(0, 0);
        assertEquals(new Point(-1, -1), view.chunk(199, 149, 400, 300));
        assertEquals(new Point(0, 0), view.chunk(200, 150, 400, 300));
        assertEquals(new Point(-2, 1), view.chunk(179, 171, 400, 300));
    }

    @Test
    void zoomsAtCursorAfterPanning() {
        var view = new WorldMapViewport(55, -77);
        view.pan(40, 35);
        double x = view.blockX(65, 500), z = view.blockZ(232, 300);
        view.zoom(65, 232, 500, 300, 3);
        assertEquals(x, view.blockX(65, 500), 1e-9);
        assertEquals(z, view.blockZ(232, 300), 1e-9);
    }

    @Test
    void limitsTerrainTileRequestsToSafeCoordinatesAndZoom() {
        assertTrue(new Tile(-1, 1, 0).valid());
        assertTrue(new Tile(0, 0, 8).valid());
        assertEquals(1, new Tile(0, 0, 0).step());
        assertEquals(8192, new Tile(0, 0, 8).span());
        assertFalse(new Tile(Integer.MIN_VALUE, 0, 6).valid());
        assertFalse(new Tile(0, Integer.MAX_VALUE, 0).valid());
        assertFalse(new Tile(0, 0, 9).valid());
        assertFalse(new Tile(0, 0, -1).valid());
    }
}
