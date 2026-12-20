package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class AssemblyLayoutTest {
    @Test void everyBarrelLengthHasRoomForTheBarrelAndARearIntake() {
        for (int bays = 1; bays <= SteamOrdnance.MAX_BAYS; bays++) {
            var layout = OrdnanceAssembly.layout(true, bays);
            assertEquals(5 + bays, layout.length());
            assertEquals(bays, layout.bays());
            check(layout, true, 5 * layout.length() - 1);
        }
    }

    @Test void pressOnlyUsesFiveFloorAndThreeWallFrames() {
        var layout = OrdnanceAssembly.layout(false, 0);
        assertEquals(3, layout.length());
        check(layout, false, 8);
    }

    private static void check(OrdnanceAssembly.Layout layout, boolean forge, int frames) {
        for (var front : Direction.Plane.HORIZONTAL) {
            var cells = new HashSet<BlockPos>();
            for (int x=0; x<layout.length(); x++) for (int y=0; y<layout.height(); y++)
                for (int z=0; z<layout.depth(); z++) {
                    var pos = OrdnanceAssembly.cell(BlockPos.ZERO, front, x, y, z);
                    if (layout.frame(y,z)) assertTrue(cells.add(pos));
                }
            assertTrue(cells.remove(BlockPos.ZERO));
            assertEquals(frames,cells.size());
            assertFalse(cells.contains(BlockPos.ZERO.above()));
            assertTrue(cells.contains(OrdnanceAssembly.cell(BlockPos.ZERO, front,
                    OrdnanceAssembly.steamColumn(forge), 0, OrdnanceAssembly.rear(forge))));
        }
    }
}
