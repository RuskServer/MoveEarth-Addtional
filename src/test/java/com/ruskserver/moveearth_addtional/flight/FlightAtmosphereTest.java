package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlightAtmosphereTest {
    @Test void densityIsContinuousAndBounded() {
        assertEquals(1, FlightAtmosphere.density(-64));
        assertEquals(.96, FlightAtmosphere.density(111), 1e-9);
        assertEquals(.88, FlightAtmosphere.density(192), 1e-9);
        assertEquals(.83, FlightAtmosphere.density(256), 1e-9);
        assertEquals(.08, FlightAtmosphere.density(4096), 1e-9);
        for (int y = 0; y < 2100; y++) {
            double diff = FlightAtmosphere.density(y) - FlightAtmosphere.density(y + 1);
            assertTrue(diff >= 0 && diff < .0011);
        }
    }

    @Test void hudBandsUseWorldHeight() {
        int[] edges = {63,110,192,220,400,700,1200};
        String[] bands = {"below","very_low","low","cloud","middle","high","very_high","stratosphere"};
        for (int i = 0; i < edges.length; i++) {
            assertEquals(bands[i], FlightAtmosphere.band(edges[i] - .01));
            assertEquals(bands[i + 1], FlightAtmosphere.band(edges[i]));
        }
    }

    @Test void dragLiftAndControlLoadsScaleOnce() {
        double rho = FlightAtmosphere.density(1024);
        var front = new Vec3(0, 0, -1);
        var up = new Vec3(0, 1, 0);
        for (boolean control : new boolean[]{true, false}) {
            var wing = new WingForces.Panel(Vec3.ZERO, front, up, control, 1);
            for (int speed : new int[]{10, 40}) {
                var v = front.scale(speed);
                double base = WingForces.force(wing, v, 1).y;
                assertTrue(base > 0);
                assertEquals(base * .35, WingForces.force(wing, v, 1, rho).y, 1e-9);
                assertEquals(FlightDrag.pressure(-speed, .8) * .35, FlightDrag.pressure(-speed, .8, rho), 1e-9);
            }
        }
    }

    @Test void stallWarningAccountsForThinAirAndLiftCap() {
        assertFalse(WingForces.stalling(1, 10, 0, 10, FlightAtmosphere.density(111)));
        assertTrue(WingForces.stalling(1, 10, 0, 10, FlightAtmosphere.density(1024)));
        assertFalse(WingForces.stalling(1, 18, 0, 10, FlightAtmosphere.density(1024)));
        assertFalse(WingForces.stalling(1, 90, 0, 10, FlightAtmosphere.density(2048)));
        assertTrue(WingForces.stalling(1, 90, 0, 32, FlightAtmosphere.density(2048)));
    }
}
