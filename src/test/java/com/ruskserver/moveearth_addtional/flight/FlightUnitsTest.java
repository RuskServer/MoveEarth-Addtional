package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightUnitsTest {
    private static List<BlockPos> thruster(BlockPos center, Direction face) {
        return java.util.stream.Stream.of(center, center.relative(face)).flatMap(p ->
                java.util.stream.StreamSupport.stream(ProjectorGrid.plane(p, face).spliterator(), false)
                        .map(BlockPos::immutable)).toList();
    }

    @Test void sharedWallsBelongToSurvivingEngineOnAllAxes() {
        var origin = new BlockPos(-16, 64, 15);
        for (var face : Direction.values()) {
            var side = face.getAxis().isVertical() ? Direction.EAST : face.getClockWise();
            var cells = thruster(origin, face);
            var neighbor = thruster(origin.relative(side, 2), face);
            for (var target : cells) {
                var taken = FlightUnits.exclusive(target, cells, List.of(neighbor));
                if (neighbor.contains(target)) assertTrue(taken.isEmpty());
                else {
                    assertEquals(12, taken.size());
                    assertTrue(taken.contains(target));
                    assertTrue(java.util.Collections.disjoint(taken, neighbor));
                }
            }
            assertEquals(18, cells.size());
            assertEquals(cells, FlightUnits.exclusive(origin, cells, List.of(thruster(origin.relative(side, 3), face))));
            assertTrue(FlightUnits.exclusive(origin.relative(side, 3), cells, List.of()).isEmpty());
        }
    }
}
