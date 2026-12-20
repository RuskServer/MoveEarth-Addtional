package com.ruskserver.moveearth_addtional.client.flight.effects;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GroundWashTest {
    @Test void washRequiresThrustTowardNearbyGround() {
        assertEquals(0,GroundWash.strength(1,1,5,5));
        assertEquals(0,GroundWash.strength(1,1,5,7));
        assertEquals(0,GroundWash.strength(0,1,5,1));
        assertEquals(0,GroundWash.strength(1,-1,5,1));
        assertEquals(0,GroundWash.strength(1,0,5,1));
        assertEquals(1,GroundWash.strength(1,1,5,2));
        assertEquals(.5,GroundWash.strength(1,1,5,4.25),1.e-8);
        assertTrue(GroundWash.strength(1,.5,5,2)<1);
    }
}
