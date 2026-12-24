package com.ruskserver.moveearth_addtional.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

class ReadyStockTest {
    @Test void manualDriveOnlyCorrectsSideSlip() {
        var v = new Vec3(4, 0, 40);
        var f = new Vec3(0, 0, 1);
        assertEquals(0, FlightDrag.lateralCorrection(f,v).z, 1e-9);
        assertTrue(FlightDrag.lateralCorrection(f,v).x < 0);
        assertTrue(FlightDrag.horizontalCommand(f,v,26).z < 0);
    }
    @Test void largeRoundsNeedThreeRows() {
        var stock = new ReadyStock();
        stock.layout(0,3);
        assertEquals(64, stock.capacity(460,1500));
        stock.layout(1,3);
        assertEquals(0, stock.capacity(460,1500));
    }
    @Test void arenaRackCannotUnderflowOrBankDeliveries() {
        var stock = new ReadyStock();
        assertEquals(0, stock.capacity(250,60));
        assertEquals(256, stock.capacity(20,320));
        stock.layout(0, 2);
        assertFalse(stock.refill());
        for (int i=0; i<192; i++) assertTrue(stock.fire(250,60));
        assertFalse(stock.fire(250,60));
        assertEquals(0,stock.remaining(250,60));
        assertEquals(100,ShellHoist.travelTicks(stock.missingCaliber()));
        assertTrue(stock.refill());
        assertEquals(1,stock.remaining(250,60));
        assertTrue(stock.fire(250,60));
    }

    @Test void muzzleUsesTheBarrelOffsetOnEveryAxis() {
        var rear = new BlockPos(10,6,1);
        for (var facing : Direction.values()) {
            var d = CannonDesign.DEFAULT;
            var expected = Vec3.atCenterOf(rear).add(0,d.boreHeight()-.5,0)
                    .add(Vec3.atLowerCornerOf(facing.getNormal()).scale(17-.48));
            assertEquals(0,expected.distanceTo(CannonAxis.muzzle(rear,facing,17,d)),1e-9);
        }
    }
}
