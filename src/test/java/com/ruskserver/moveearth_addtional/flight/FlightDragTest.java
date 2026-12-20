package com.ruskserver.moveearth_addtional.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightDragTest {
    @Test void coastAndSlipLeaveReverseBrakingAvailable() {
        var front = new net.minecraft.world.phys.Vec3(0,0,-1);
        var velocity = front.scale(26);
        assertEquals(1.4, FlightDrag.horizontalCommand(front,velocity,0).z,1e-8);
        assertEquals(7, FlightDrag.horizontalCommand(front,velocity,-26).z,1e-8);
        assertEquals(-7, FlightDrag.horizontalCommand(front,velocity.reverse(),26).z,1e-8);
        var drift = FlightDrag.horizontalCommand(front,velocity.add(20,4,0),26);
        assertEquals(-2.1, drift.x,1e-8);
        assertEquals(0, drift.y,1e-8);
        assertEquals(0, drift.z,1e-8);
    }

    @Test void cruiseAssistUsesOnlyPoweredForwardFlight() {
        assertEquals(0.0, FlightDrag.cruiseAssist(100, -20), 1e-9);
        assertEquals(0.0, FlightDrag.cruiseAssist(0, 30), 1e-9);
        assertEquals(75.0, FlightDrag.cruiseAssist(100, 6.5), 1e-9);
        assertEquals(300.0, FlightDrag.cruiseAssist(100, 26), 1e-9);
        assertEquals(4 * FlightDrag.pressure(13, 1), FlightDrag.pressure(26, 1), 1e-9);
    }

    @Test void taperedPanelsGiveLessDragThanAnEqualFlatArea() {
        double flat = FlightDrag.pressure(10, FlightDrag.pressureFactor(0, 0));
        double tapered = FlightDrag.pressure(10, FlightDrag.pressureFactor(1, 0));
        assertTrue(flat < tapered && tapered < 0);
    }

    @Test void oppositeEndsResistYawWithoutAcceleratingTheCenter() {
        double bow = FlightDrag.pressure(3, 1), stern = FlightDrag.pressure(-3, 1);
        assertEquals(0, bow + stern);
        assertTrue(3 * bow - 3 * stern < 0);
    }
}
