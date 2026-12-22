package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.flight.AviationLights.Kind.*;
import static com.ruskserver.moveearth_addtional.flight.AviationLights.resolve;
import static org.junit.jupiter.api.Assertions.*;

class AviationLightsTest {
    @Test void depthBiasPreservesProjectedCenterAndSizeAtAnyAngle() {
        for (double distance : new double[]{.11,1,12,320}) {
            for (double cosine : new double[]{-.5,0,.3,.7,1}) {
                double scale=AviationLights.lensScale(distance,cosine);
                assertTrue(scale>=.5 && scale<1);
                assertTrue(distance*(1-scale)<.29);
                double z=distance*.8;
                for(double x:new double[]{-.4*distance,.3*distance,.68+.012*distance})
                    assertEquals(x/z,(x*scale)/(z*scale),1e-12);
            }
            assertTrue(AviationLights.lensScale(distance,0)<AviationLights.lensScale(distance,1));
        }
    }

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
    @Test void glassFollowsBeaconAndDoubleFlashButNavigationLightsStaySteady() {
        for (var kind:new AviationLights.Kind[]{PORT,STARBOARD,TAIL,LANDING}) {
            assertEquals(1,kind.lensBrightness(0,true),1e-6);
            assertEquals(1,kind.lensBrightness(12,true),1e-6);
            assertEquals(.14,kind.lensBrightness(0,false),1e-6);
        }
        assertEquals(1,BEACON.lensBrightness(0,true),1e-6);
        assertEquals(.14,BEACON.lensBrightness(12,true),1e-6);
        for (double t:new double[]{1.25,5.25}) assertEquals(1,STROBE.lensBrightness(t,true),1e-6);
        assertEquals(.14,STROBE.lensBrightness(3,true),1e-6);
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
