package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlightShotChunksTest {
    @Test
    void longShotChecksEachChunkOnce() {
        var visited = new ArrayList<Integer>();
        assertEquals(384, FlightShotChunks.loadedDistance(new Vec3(.5, 80, .5), new Vec3(1, 0, 0), 384,
                (x, z) -> { visited.add(x); return true; }));
        assertEquals(25, visited.size());
        assertEquals(0, visited.getFirst());
        assertEquals(24, visited.getLast());
    }

    @Test
    void stopsJustBeforeEnteringUnloadedNegativeChunk() {
        var visited = new ArrayList<Integer>();
        assertEquals(.25 - 1e-5, FlightShotChunks.loadedDistance(new Vec3(.25, 80, .5), new Vec3(-1, 0, 0), 96,
                (x, z) -> { visited.add(x); return x >= 0; }), 1e-10);
        assertEquals(List.of(0, -1), visited);
    }

    @Test
    void verticalShotChecksOnlyItsStartingChunk() {
        var visited = new ArrayList<Integer>();
        assertEquals(96, FlightShotChunks.loadedDistance(new Vec3(-.25, 80, .5), new Vec3(0, 1, 0), 96,
                (x, z) -> { visited.add(x); return true; }));
        assertEquals(List.of(-1), visited);
    }

    @Test
    void reachesAnExactDiagonalBoundaryWithoutDoubleVisiting() {
        var visited = new ArrayList<String>();
        var direction = new Vec3(1, 0, -1).normalize();
        FlightShotChunks.loadedDistance(new Vec3(8, 80, 8), direction, 30,
                (x, z) -> { visited.add(x + "," + z); return true; });
        assertEquals(List.of("0,0", "1,-1"), visited);
    }
}
