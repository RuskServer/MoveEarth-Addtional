package com.ruskserver.moveearth_addtional.s2.map;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldMapGeometryTest {
    @Test
    void acceptsOrderedConcaveAreaAndItsReverse() {
        var corners = List.of(at(-32, 0), at(16, 0), at(16, 32), at(0, 16), at(-32, 32));
        assertTrue(WorldMapGeometry.simpleArea(corners));
        assertTrue(WorldMapGeometry.simpleArea(corners.reversed()));
    }

    @Test
    void rejectsCrossingEdgesWithNonZeroArea() {
        assertFalse(WorldMapGeometry.simpleArea(List.of(at(0, 0), at(32, 32), at(0, 32), at(16, 0))));
    }

    @Test
    void rejectsRetracedAndCollinearEdges() {
        assertFalse(WorldMapGeometry.simpleArea(List.of(at(0, 0), at(32, 0), at(16, 0), at(16, 32))));
        assertFalse(WorldMapGeometry.simpleArea(List.of(at(0, 0), at(16, 0), at(32, 0))));
    }

    private static WorldMapGeometry.Point at(int x, int z) {
        return new WorldMapGeometry.Point(x, z);
    }
}
