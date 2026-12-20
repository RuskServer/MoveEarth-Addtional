package com.ruskserver.moveearth_addtional.client.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightMixTest {
    @Test void parkedAircraftIsSilentEvenWithStallFlag() {
        var mix = FlightMix.cockpit(true,0,0,90,true,0,false);
        assertEquals(0f,mix.engine().gain());
        assertEquals(0f,mix.wind().gain());
        assertEquals(0f,mix.buffet().gain());
    }

    @Test void glideKeepsWindButNotEngineAndDoesNotDoubleCountClimb() {
        var plane = FlightMix.cockpit(true,15,9,0,false,0,false);
        var ship = FlightMix.cockpit(false,12,9,0,false,0,false);
        assertEquals(0f,plane.engine().gain());
        assertTrue(plane.wind().gain()>0);
        assertEquals(plane.wind(),ship.wind());
    }

    @Test void engineTracksPowerAndBoosterCanRunAlone() {
        assertTrue(FlightMix.engine(.2,false).pitch()<FlightMix.engine(1,false).pitch());
        assertTrue(FlightMix.engine(0,true).gain()>FlightMix.engine(1,false).gain());
        assertEquals(FlightMix.engine(1,false),FlightMix.engine(20,false));
    }

    @Test void buffetDependsOnIncidenceAndMode() {
        assertEquals(0f,FlightMix.cockpit(false,18,0,45,false,1,false).buffet().gain());
        assertEquals(0f,FlightMix.cockpit(true,18,0,6,false,1,false).buffet().gain());
        assertTrue(FlightMix.cockpit(true,18,0,-24,false,1,false).buffet().gain()>0);
        assertTrue(FlightMix.cockpit(true,18,0,6,true,1,false).buffet().gain()>0);
    }
}
