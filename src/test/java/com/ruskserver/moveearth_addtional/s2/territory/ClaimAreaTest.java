package com.ruskserver.moveearth_addtional.s2.territory;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Set;

import static com.ruskserver.moveearth_addtional.s2.territory.ChunkClaimGeometry.pack;
import static org.junit.jupiter.api.Assertions.*;

class ClaimAreaTest {
    @Test
    void countsBothCornersAndSupportsNegativeChunks() {
        var area = ClaimArea.between(-8, 3, -5, -4);
        assertEquals(32, area.size());
        assertTrue(area.withinReach(0, 0));
        assertFalse(area.withinReach(1, 0));
        assertEquals(0, ClaimArea.between(-8, 4, -5, -4).size());
        assertEquals(0, ClaimArea.between(Integer.MAX_VALUE, 0, Integer.MIN_VALUE, 0).size());
        assertEquals(0, new ClaimArea(1, 0, 0, 0).size());
    }

    @Test
    void extendsFromExistingBordersWithoutCrossingAGapOrADiagonal() {
        long first = pack(-3, -1);
        long second = pack(0, 0);
        var assigned = new LinkedHashMap<Long, String>();
        assigned.put(first, "outpost");
        assigned.put(second, "capital");
        var linked = pack(-3, 0);
        var far = pack(-3, 1);
        var diagonal = pack(-1, 1);
        ChunkClaimGeometry.extend(Set.of(first, second, linked, far, diagonal), assigned);
        assertEquals("outpost", assigned.get(far));
        assertEquals("capital", assigned.get(second));
        assertFalse(assigned.containsKey(diagonal));
    }
}
