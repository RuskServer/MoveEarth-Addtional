package com.ruskserver.moveearth_addtional.shipyard;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShipyardBuildSpaceTest {
    @Test void nearbyOrTouchingBodiesDoNotBlock(){
        assertFalse(ShipyardBuildSpace.overlaps(0,0,0,10,10,10,20,0,0,25,5,5));
        assertFalse(ShipyardBuildSpace.overlaps(0,0,0,10,10,10,10,0,0,15,5,5));
        assertFalse(ShipyardBuildSpace.overlaps(0,0,0,10,10,10,0,12,0,5,15,5));
    }
    @Test void largeBodyReachingIntoBuildSpaceBlocksRegardlessOfAnchor(){
        assertTrue(ShipyardBuildSpace.overlaps(0,0,0,10,10,10,-100,2,2,2,4,4));
        assertTrue(ShipyardBuildSpace.overlaps(-20,0,-20,-10,10,-10,-15,2,-15,-12,4,-12));
    }
    @Test void invalidPhysicsBoundsFailClosed(){
        assertTrue(ShipyardBuildSpace.overlaps(0,0,0,10,10,10,Double.NaN,0,0,2,2,2));
        assertTrue(ShipyardBuildSpace.overlaps(0,0,0,10,10,10,4,0,0,2,2,2));
    }
}
