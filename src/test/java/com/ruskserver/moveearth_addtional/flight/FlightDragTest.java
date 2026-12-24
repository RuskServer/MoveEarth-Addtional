package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightDragTest {
    @Test void horizontalResistancePreservesLiftAndBraking() {
        Vec3 v = new Vec3(40, 50, 0);
        assertEquals(0, FlightDrag.extraResistance(20, 10000, false));
        assertEquals(.56, FlightDrag.extraResistance(40, 800, false), 1e-9);
        assertEquals(.084, FlightDrag.extraResistance(40, 800, true), 1e-9);
        assertEquals(.49, FlightDrag.extraResistance(30, 9228, false), 1e-9);
        var drag = FlightDrag.highSpeedDrag(v, new Vec3(-100, -100, 40), 800, false);
        assertEquals(-56, drag.x, 1e-9);
        assertEquals(0, drag.y, 1e-9);
        assertEquals(0, drag.z, 1e-9);
        assertEquals(0, FlightDrag.largeDriveLoss(v, new Vec3(-100, 10, 0)).length());
        assertEquals(-8, FlightDrag.largeDriveLoss(v, new Vec3(100, 10, 0)).x, 1e-9);
        assertEquals(0, FlightDrag.largeDriveLoss(v, new Vec3(100, 10, 0)).y, 1e-9);
        assertTrue(FlightDrag.highSpeedDrag(v, new Vec3(-790,0,0), 1, false).length() <= 10);
    }

    @Test void terminalSpeedTargetsForLevelFlight() {
        checkSpeed(50, 768, .70, 39, 40);
        checkSpeed(49.4, 800, .70, 39, 40);
        checkSpeed(44, 9228, 1, 32, 33);
        checkSpeed(38.6, 101, 0, 33, 35);
    }

    private void checkSpeed(double oldSpeed, double mass, double largeShare, int lo, int hi) {
        for (int speed : new int[]{lo,hi}) {
            Vec3 v = new Vec3(speed,0,0);
            double net = oldSpeed*oldSpeed + FlightDrag.largeDriveLoss(v,
                    new Vec3(oldSpeed*oldSpeed*largeShare,0,0)).x
                    - speed*speed*(1+FlightDrag.extraResistance(speed,mass,false));
            assertEquals(speed == lo, net > 0, "speed " + speed);
        }
    }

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
