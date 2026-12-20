package com.ruskserver.moveearth_addtional.tracks.geometry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrackBeltMeshTest {
    private static double[] loop(double middleCompression) {
        return new double[]{
                0.5, 0.5, 0.67,
                2.5, TrackBeltMesh.quantize(-0.5 + middleCompression), 0.6,
                4.5, 0.5, 0.67};
    }

    @Test
    void cachedOutlineMatchesUntilAWheelMovesByAQuantum() {
        double[] key = loop(0);
        TrackBeltMesh mesh = TrackBeltMesh.build(key, key.length);
        assertTrue(mesh.matches(loop(0), 9));
        assertTrue(mesh.matches(loop(TrackBeltMesh.QUANTUM * 0.4), 9), "sub-quantum motion keeps the cache");
        assertFalse(mesh.matches(loop(TrackBeltMesh.QUANTUM * 2), 9));
        assertFalse(mesh.matches(loop(0), 6), "a different wheel set never matches");
    }

    @Test
    void cachedSegmentsFollowTheOutline() {
        double[] key = loop(0);
        TrackBeltMesh mesh = TrackBeltMesh.build(key, key.length);
        var outline = TrackPath.outline(List.of(new TrackPath.Circle(0.5, 0.5, 0.67),
                new TrackPath.Circle(2.5, -0.5, 0.6), new TrackPath.Circle(4.5, 0.5, 0.67)));
        assertEquals(outline.size(), mesh.segments);
        double total = 0;
        for (int index = 0; index < mesh.segments; index++) {
            assertEquals(total, mesh.distance[index], 1e-9);
            assertEquals(1, Math.hypot(mesh.normalAlong[index], mesh.normalHeight[index]), 1e-6);
            total += mesh.length[index];
        }
    }

    @Test
    void distantBeltsUseCoarserDetail() {
        assertEquals(0, TrackBeltMesh.detail(10 * 10));
        assertEquals(1, TrackBeltMesh.detail(30 * 30));
        assertEquals(2, TrackBeltMesh.detail(60 * 60));
        assertEquals(0, TrackBeltMesh.detail(Double.NaN));
        assertEquals(10, TrackBeltMesh.pieces(2.8, 0.28, 0));
        assertEquals(5, TrackBeltMesh.pieces(2.8, 0.28, 1));
        assertEquals(3, TrackBeltMesh.pieces(2.8, 0.28, 2));
        assertEquals(1, TrackBeltMesh.pieces(0.01, 0.28, 0));
    }
}
