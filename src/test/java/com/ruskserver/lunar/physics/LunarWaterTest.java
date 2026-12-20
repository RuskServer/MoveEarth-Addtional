package com.ruskserver.lunar.physics;

import com.ruskserver.lunar.physics.LunarPhysics.Body;
import com.ruskserver.lunar.physics.LunarPhysics.Cell;
import com.ruskserver.lunar.physics.LunarPhysics.Rotation;
import com.ruskserver.lunar.physics.LunarPhysics.Vec;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarWaterTest {
    @Test
    void denseAndSparseCapturesApplyTheSameBuoyancyToTiltedHull() {
        Cell localWater = new Cell(0, 0, 0);
        LunarPhysics physics = new LunarPhysics(new Vec(0, -9.8, 0));
        Body dense = tiltedHull();
        Body sparse = tiltedHull();
        physics.setWaterSamples(Map.of(localWater, .875f));
        physics.applyWater(dense);
        physics.setWaterSamples(Map.of(localWater, .875f, new Cell(9000, 0, 9000), 1f));
        physics.applyWater(sparse);

        assertTrue(dense.velocity().y() > 0);
        assertEquals(dense.velocity(), sparse.velocity());
    }

    @Test
    void reusingDenseStorageClearsWaterCellsThatAreNoLongerPresent() {
        LunarPhysics physics = new LunarPhysics(new Vec(0, -9.8, 0));
        Cell first = new Cell(-1, 0, 0), middle = new Cell(0, 0, 0), last = new Cell(1, 0, 0);
        physics.setWaterSamples(Map.of(first, 1f, middle, 1f, last, 1f));
        physics.setWaterSamples(Map.of(first, 1f, last, 1f));
        Body body = new Body(false, Vec.ZERO, Rotation.IDENTITY, Map.of(middle, 1.));
        physics.applyWater(body);

        assertEquals(Vec.ZERO, body.velocity());
    }

    private static Body tiltedHull() {
        return new Body(false, new Vec(0, .15, 0), Rotation.around(LunarPhysics.Z_AXIS, .12),
            Map.of(new Cell(0, 0, 0), 1.));
    }
}
