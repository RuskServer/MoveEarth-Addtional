package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlightBoostersLinkTest {
    @Test
    void readsContiguousCasingsBehindNozzleAcrossChunkBoundary() {
        BlockPos nozzle = new BlockPos(15,70,0);
        BlockPos first = nozzle.east(), second = first.east();
        Set<BlockPos> casings = Set.of(first,second,second.east(2),nozzle.west(),first.above());
        assertEquals(List.of(first,second),FlightBoosters.linkedCases(nozzle,Direction.WEST,casings::contains));
    }

    @Test
    void capsAttachmentsForVerticalBooster() {
        BlockPos nozzle = new BlockPos(0,70,0);
        assertEquals(List.of(nozzle.above(),nozzle.above(2),nozzle.above(3),nozzle.above(4)),
                FlightBoosters.linkedCases(nozzle,Direction.DOWN,cell -> true));
    }

    @Test
    void groundFacingNozzleCanLaunchFromThePad() {
        assertFalse(FlightBoosters.terrainBlocksExhaust(new Vec3(.25, -.97, 0), () -> true));
        assertTrue(FlightBoosters.terrainBlocksExhaust(new Vec3(.97, -.25, 0), () -> true));
        assertTrue(FlightBoosters.terrainBlocksExhaust(new Vec3(0, 1, 0), () -> true));
        assertFalse(FlightBoosters.terrainBlocksExhaust(new Vec3(0, 1, 0), () -> false));
    }

    @Test
    void latchesShortIgnitionAndDoesNotRepeatWhileHeld() {
        var ignition = new FlightBoosters.Ignition();
        ignition.input(false, 30);
        ignition.input(true, 30);
        ignition.input(false, 30);
        assertTrue(ignition.requested(30));
        ignition.finish();
        assertFalse(ignition.requested(31));

        ignition.input(true, 32);
        assertTrue(ignition.requested(40));
        assertFalse(ignition.requested(41));
        ignition.input(true, 42);
        assertFalse(ignition.requested(42));
    }
}
