package com.ruskserver.moveearth_addtional.compat.framedblocks;

import java.util.List;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class FramedAreaMathTest {
    private static final double EPSILON = 1e-9;

    @Test void fullCubeProjectsOneOnEveryAxis() {
        var areas = FramedAreaMath.silhouetteAreas(List.of(new AABB(0, 0, 0, 1, 1, 1)));
        assertArrayEquals(new double[] {1, 1, 1}, areas, EPSILON);
    }

    @Test void bottomSlabHalvesTheSideProjections() {
        var areas = FramedAreaMath.silhouetteAreas(List.of(new AABB(0, 0, 0, 1, 0.5, 1)));
        assertArrayEquals(new double[] {0.5, 1, 0.5}, areas, EPSILON);
    }

    @Test void overlappingBoxesAreNotDoubleCounted() {
        var areas = FramedAreaMath.silhouetteAreas(List.of(
                new AABB(0, 0, 0, 1, 1, 0.5),
                new AABB(0, 0, 0.5, 1, 1, 1)));
        assertArrayEquals(new double[] {1, 1, 1}, areas, EPSILON);
    }

    @Test void disjointBoxesAddUp() {
        var areas = FramedAreaMath.silhouetteAreas(List.of(
                new AABB(0, 0, 0, 0.5, 1, 1),
                new AABB(0.5, 0, 0, 1, 1, 1)));
        assertArrayEquals(new double[] {1, 1, 1}, areas, EPSILON);
    }

    @Test void staircaseShowsTelescopingFrontAndSteppedSide() {
        // Four steps rising along +x, each a quarter wide and full depth.
        var steps = List.of(
                new AABB(0, 0, 0, 0.25, 0.25, 1),
                new AABB(0.25, 0, 0, 0.5, 0.5, 1),
                new AABB(0.5, 0, 0, 0.75, 0.75, 1),
                new AABB(0.75, 0, 0, 1, 1, 1));
        var areas = FramedAreaMath.silhouetteAreas(steps);
        // Wind along +x sees the tallest silhouette: full height, full depth.
        // Wind along +y sees the whole footprint. Wind along +z sees the stepped side:
        // 0.25 * (0.25 + 0.5 + 0.75 + 1.0) = 0.625.
        assertArrayEquals(new double[] {1, 1, 0.625}, areas, EPSILON);
    }

    @Test void emptyShapeHasNoArea() {
        assertArrayEquals(new double[] {0, 0, 0}, FramedAreaMath.silhouetteAreas(List.of()), EPSILON);
    }
}
