package com.ruskserver.lunar.physics;

import com.ruskserver.lunar.physics.LunarPhysics.Body;
import com.ruskserver.lunar.physics.LunarPhysics.Cell;
import com.ruskserver.lunar.physics.LunarPhysics.Collider;
import com.ruskserver.lunar.physics.LunarPhysics.Rotation;
import com.ruskserver.lunar.physics.LunarPhysics.Vec;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarGroundContactTest {
    private static final List<Collider> SLAB = List.of(Collider.fromBounds(Vec.ZERO, new Vec(1, .5, 1)));

    @Test
    void yawedHullGlidesOverSlabSeams() {
        Body hull = slide(false);
        assertTrue(hull.center().x() > 4.8, () -> "Travel ended at " + hull.center());
        assertTrue(hull.velocity().x() > 2.4, () -> "Unexpected braking: " + hull.velocity());
        assertEquals(1, hull.center().y(), .004);
    }

    @Test
    void exposedStepStillBlocksTheHull() {
        Body hull = slide(true);
        for (int x : new int[]{0, 2}) for (int z : new int[]{0, 2}) {
            Vec corner = hull.toWorld(new Vec(x, 0, z));
            assertTrue(corner.x() < 5.01 || corner.y() >= .99, () -> "Hull penetrated the riser: " + corner);
        }
        assertTrue(hull.center().x() < 4.5);
    }

    @Test
    void highSpeedSweepStopsAtThinTerrain() {
        Cell floor = new Cell(0, 0, 0);
        Collider thin = Collider.fromBounds(Vec.ZERO, new Vec(1, .125, 1));
        Body terrain = new Body(true, Vec.ZERO, Rotation.IDENTITY, Map.of(floor, 1.), Map.of(floor, List.of(thin)));
        Body hull = new Body(false, new Vec(0, 1, 0), Rotation.around(LunarPhysics.Y_AXIS, .16), Map.of(floor, 1.));
        LunarPhysics physics = new LunarPhysics(Vec.ZERO);
        physics.add(hull);
        physics.add(terrain);
        hull.restoreMotion(new Vec(0, -180, 0), new Vec(0, .45, 0));

        physics.step();

        assertTrue(hull.center().y() >= .62, () -> "Hull tunneled through the thin floor: " + hull.center());
    }

    @Test
    void largeHullSweepStopsAtNarrowTerrain() {
        var cells = new LinkedHashMap<Cell, Double>();
        for (int x = -8; x < 8; x++) {
            for (int z = -4; z < 4; z++) cells.put(new Cell(x, 0, z), 1.);
        }
        var floor = new Cell(0, 0, 0);
        var thin = Collider.fromBounds(Vec.ZERO, new Vec(1, .125, 1));
        var terrain = new Body(true, Vec.ZERO, Rotation.IDENTITY, Map.of(floor, 1.), Map.of(floor, List.of(thin)));
        var hull = new Body(false, new Vec(0, 1, 0), Rotation.around(LunarPhysics.Y_AXIS, .16), cells);
        var physics = new LunarPhysics(Vec.ZERO);
        physics.add(hull);
        physics.add(terrain);
        hull.restoreMotion(new Vec(0, -180, 0), new Vec(0, .45, 0));

        physics.step();

        assertTrue(hull.center().y() >= .62, () -> "Large hull tunneled through a narrow platform: " + hull.center());
    }

    @Test
    void massOnlyCellsShiftTheCenterWithoutAddingCollision() {
        Cell decoration = new Cell(1, 0, 0);
        Body hull = new Body(false, Vec.ZERO, Rotation.IDENTITY,
            Map.of(new Cell(0, 0, 0), 1., decoration, .25), Map.of(decoration, List.of()));
        assertEquals(1.25, hull.mass(), 1e-12);
        assertEquals(.7, hull.center().x(), 1e-12);
        assertNull(LunarPhysics.trace(hull, new Vec(1.5, 2, .5), new Vec(1.5, -1, .5)));
    }

    private static Body slide(boolean step) {
        var cells = new LinkedHashMap<Cell, Double>();
        var shapes = new LinkedHashMap<Cell, List<Collider>>();
        for (int x = -6; x < 12; x++) {
            for (int z = -6; z <= 6; z++) {
                var cell = new Cell(x, 0, z);
                cells.put(cell, 1.);
                if (!step || x < 5) shapes.put(cell, SLAB);
            }
        }
        var terrain = new Body(true, Vec.ZERO, Rotation.IDENTITY, cells, shapes);
        var hull = new Body(false, new Vec(-.2, .5, .18), Rotation.around(LunarPhysics.Y_AXIS, .37),
            Map.of(new Cell(0, 0, 0), 1., new Cell(0, 0, 1), 1., new Cell(1, 0, 0), 1., new Cell(1, 0, 1), 1.));
        var physics = new LunarPhysics(new Vec(0, -9.8, 0));
        physics.add(hull);
        physics.add(terrain);
        hull.setVelocity(new Vec(5, 0, 0));
        for (int stepIndex = 0; stepIndex < 120; stepIndex++) physics.step();
        return hull;
    }
}
