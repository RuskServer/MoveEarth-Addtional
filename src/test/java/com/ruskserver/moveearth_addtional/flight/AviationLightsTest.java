package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.flight.AviationLights.Kind.*;
import static com.ruskserver.moveearth_addtional.flight.AviationLights.resolve;
import static org.junit.jupiter.api.Assertions.*;

class AviationLightsTest {
    @Test void mountingFollowsCockpit() {
        for (var front:Direction.Plane.HORIZONTAL) {
            assertEquals(PORT,resolve(AUTO,front.getCounterClockWise(),front));
            assertEquals(STARBOARD,resolve(AUTO,front.getClockWise(),front));
            assertEquals(TAIL,resolve(AUTO,front.getOpposite(),front));
            assertEquals(LANDING,resolve(AUTO,front,front));
            assertEquals(BEACON,resolve(AUTO,Direction.UP,front));
            assertEquals(STROBE,resolve(AUTO,Direction.DOWN,front));
            assertEquals(PORT,resolve(PORT,Direction.DOWN,front));
        }
        assertEquals(TAIL,resolve(AUTO,Direction.NORTH,null));
    }
    @Test void pulseAndAngle() {
        assertTrue(STROBE.intensity(1,1)>1);
        assertEquals(0,STROBE.intensity(3,1));
        assertTrue(STROBE.intensity(5,1)>1);
        assertEquals(0,STROBE.intensity(20,1));
        assertEquals(0,BEACON.intensity(12,1));
        assertTrue(LANDING.intensity(0,1)>10*LANDING.intensity(0,.7));
        assertTrue(PORT.intensity(0,-.25)>.6);
        assertEquals(0,PORT.intensity(0,-1));
    }
}
