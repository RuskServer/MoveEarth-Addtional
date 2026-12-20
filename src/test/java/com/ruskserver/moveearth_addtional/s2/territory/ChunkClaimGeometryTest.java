package com.ruskserver.moveearth_addtional.s2.territory;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static com.ruskserver.moveearth_addtional.s2.territory.ChunkClaimGeometry.pack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkClaimGeometryTest {
    @Test
    void connectsAcrossAnEdgeAtNegativeCoordinates() {
        long anchor = pack(-1, -1);
        assertTrue(ChunkClaimGeometry.connected(Set.of(anchor, pack(0, -1)), anchor));
        assertFalse(ChunkClaimGeometry.connected(Set.of(anchor, pack(0, 0)), anchor));
    }

    @Test
    void rejectsRemovingTheOnlyLinkToAnotherChunk() {
        long anchor = pack(2, 2);
        long link = pack(3, 2);
        long end = pack(4, 2);
        assertTrue(ChunkClaimGeometry.connected(Set.of(anchor, link, end), anchor));
        assertFalse(ChunkClaimGeometry.connected(Set.of(anchor, end), anchor));
        assertTrue(ChunkClaimGeometry.connected(Set.of(anchor, link), anchor));
        assertFalse(ChunkClaimGeometry.connected(Set.of(link, end), anchor));
    }

    @Test
    void bulkClaimCannotExtendAcrossAnIslandBoundary() {
        long first = pack(1, 2);
        long sameIsland = pack(2, 2);
        long otherIsland = pack(3, 2);
        var assignments = new HashMap<>(Map.of(first, "core"));
        ChunkClaimGeometry.extend(Set.of(first, sameIsland, otherIsland), assignments,
                (from, to) -> !to.equals(otherIsland));
        assertEquals(Map.of(first, "core", sameIsland, "core"), assignments);
    }
}
