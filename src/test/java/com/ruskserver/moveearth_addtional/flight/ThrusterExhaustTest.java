package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThrusterExhaustTest {
    @Test
    void sideBySideOutletsCanRunButAnEngineInFrontOfTheLargeLipBlocksIt() {
        for (var direction : Direction.values()) {
            var across = direction.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            var large = BlockPos.ZERO;
            var small = large.relative(across, 2);
            var medium = large.relative(across.getOpposite(), 2);
            var separate = Set.of(large, small, medium, medium.relative(direction.getOpposite()));

            assertTrue(ThrusterExhaust.clear(large, direction, true, separate::contains));
            assertTrue(ThrusterExhaust.clear(small, direction, false, separate::contains));
            assertTrue(ThrusterExhaust.clear(medium, direction, false, separate::contains));

            var intrusion = large.relative(direction).relative(across);
            assertFalse(ThrusterExhaust.clear(large, direction, true, intrusion::equals));
            assertTrue(ThrusterExhaust.clear(large, direction, false, intrusion::equals));
        }
    }
}
