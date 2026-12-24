package com.ruskserver.moveearth_addtional.terrainlod;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerrainLodMeshTest {
    /** One recorded quad: 12 floats then r, g, b. */
    private record Quad(float[] v, int r, int g, int b) {}

    private static final class RecordingSink implements TerrainLodMesh.QuadSink {
        final List<Quad> quads = new ArrayList<>();

        @Override
        public void quad(float x0, float y0, float z0, float x1, float y1, float z1,
                         float x2, float y2, float z2, float x3, float y3, float z3, int r, int g, int b) {
            quads.add(new Quad(new float[] {x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3}, r, g, b));
        }
    }

    private static TerrainLodMesh.CellLookup lookupOf(Map<Long, Long> cells) {
        return (x, z) -> cells.getOrDefault(TerrainLodMath.cellKey(x, z), 0L);
    }

    @Test
    void emptyRegionEmitsNothing() {
        var sink = new RecordingSink();
        TerrainLodMesh.emit(lookupOf(Map.of()), 0, 0, 0, sink);
        assertTrue(sink.quads.isEmpty());
    }

    @Test
    void singleCellEmitsOneTopQuadAtLocalCoords() {
        Map<Long, Long> cells = new HashMap<>();
        cells.put(TerrainLodMath.cellKey(0, 0), TerrainCell.pack((short) 64, false, 100, 110, 120));
        var sink = new RecordingSink();
        TerrainLodMesh.emit(lookupOf(cells), 0, 0, 0, sink);
        assertEquals(1, sink.quads.size());
        Quad q = sink.quads.get(0);
        // Region-local: cell (0,0) covers blocks [0,4) x [0,4) at y=64.
        assertEquals(0f, q.v()[0]);
        assertEquals(64f, q.v()[1]);
        assertEquals(0f, q.v()[2]);
        assertEquals(4f, q.v()[6]);
        assertEquals(4f, q.v()[8]);
        assertEquals(100, q.r());
        assertEquals(110, q.g());
        assertEquals(120, q.b());
    }

    @Test
    void heightStepEmitsShadedSkirt() {
        Map<Long, Long> cells = new HashMap<>();
        cells.put(TerrainLodMath.cellKey(0, 0), TerrainCell.pack((short) 70, false, 100, 100, 100));
        cells.put(TerrainLodMath.cellKey(1, 0), TerrainCell.pack((short) 64, false, 100, 100, 100));
        var sink = new RecordingSink();
        TerrainLodMesh.emit(lookupOf(cells), 0, 0, 0, sink);
        // Two top quads plus one skirt on the shared edge (x = 4 plane), shaded 0.80.
        assertEquals(3, sink.quads.size());
        Quad skirt = sink.quads.stream().filter(q -> q.v()[0] == q.v()[3] && q.v()[3] == q.v()[6] && q.v()[6] == q.v()[9]).findFirst().orElseThrow();
        assertEquals(4f, skirt.v()[0]);
        assertEquals(64f, skirt.v()[1]);
        assertEquals(70f, skirt.v()[10]);
        assertEquals(80, skirt.r());
    }

    @Test
    void waterUsesFlatColorAndNoSkirts() {
        Map<Long, Long> cells = new HashMap<>();
        cells.put(TerrainLodMath.cellKey(0, 0), TerrainCell.pack((short) 62, true, 10, 20, 30));
        cells.put(TerrainLodMath.cellKey(1, 0), TerrainCell.pack((short) 50, false, 90, 90, 90));
        var sink = new RecordingSink();
        TerrainLodMesh.emit(lookupOf(cells), 0, 0, 0, sink);
        Quad water = sink.quads.get(0);
        assertEquals(64, water.r());
        assertEquals(96, water.g());
        assertEquals(208, water.b());
        // Water cell emits only its top quad; the land neighbor still gets its own top + skirt vs water? No:
        // water neighbor top (62) < land top (50)? land top 50 < water 62, so land gets no skirt either.
        assertEquals(2, sink.quads.size());
    }

    @Test
    void lodOneMergesTwoByTwoCells() {
        Map<Long, Long> cells = new HashMap<>();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                cells.put(TerrainLodMath.cellKey(x, z), TerrainCell.pack((short) 64, false, 80, 90, 100));
            }
        }
        var sink = new RecordingSink();
        TerrainLodMesh.emit(lookupOf(cells), 0, 0, 1, sink);
        assertEquals(1, sink.quads.size());
        Quad q = sink.quads.get(0);
        // 2x2 cells = 8x8 blocks.
        assertEquals(8f, q.v()[6]);
        assertEquals(8f, q.v()[8]);
    }

    @Test
    void missingNeighborDataGrowsNoSkirt() {
        Map<Long, Long> cells = new HashMap<>();
        cells.put(TerrainLodMath.cellKey(0, 0), TerrainCell.pack((short) 64, false, 100, 100, 100));
        var sink = new RecordingSink();
        // Only one cell present in the whole region: no neighbor data, so no skirts at all.
        TerrainLodMesh.emit(lookupOf(cells), 0, 0, 0, sink);
        assertEquals(1, sink.quads.size());
    }
}
