package com.ruskserver.moveearth_addtional.client.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightResponseTest {
    private FlightResponse cruise(double speed) {
        return FlightResponse.at(speed,1,20,0,0,0,1);
    }

    @Test void normalFlightAndDive() {
        assertEquals(0,cruise(40).fringe());
        assertEquals(.3,cruise(60).fringe(),1e-6);
        assertEquals(.8,cruise(FlightMix.airspeed(false,60,-80)).fringe(),1e-6);
        assertEquals(10,cruise(150).fov());
        assertEquals(14,cruise(500).fov());
        assertEquals(2.5,cruise(500).fringe());
    }

    @Test void ignitionDipsPeaksThenSettles() {
        assertTrue(FlightResponse.at(0,1,.9,1,0,0,1).fov()<0);
        var peak = FlightResponse.at(200,1,4,1,0,0,1);
        assertEquals(20, peak.fov());
        assertEquals(4.5, peak.fringe());
        assertTrue(FlightResponse.at(200,1,11,1,0,0,1).fov()<peak.fov());
    }

    @Test void launchPeaksThenFadesWithinOneSecond() {
        assertEquals(0,FlightResponse.launchPulse(-1));
        assertEquals(1,FlightResponse.launchPulse(0));
        assertEquals(1,FlightResponse.launchPulse(6));
        assertEquals(.5,FlightResponse.launchPulse(13));
        assertEquals(0,FlightResponse.launchPulse(20));
        assertEquals(0,FlightResponse.launchPulse(200));
    }

    @Test void intensityAndDensity() {
        assertEquals(FlightResponse.NONE,FlightResponse.at(200,1,4,1,1,1,0));
        assertEquals(7,FlightResponse.at(200,1,20,0,0,0,.5).fov());
        assertTrue(FlightResponse.at(200,.25,20,0,0,0,1).shake()<cruise(200).shake());
    }
}
