package com.ruskserver.moveearth_addtional.client.block;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BundleLayoutTest {
    @Test void fullWidthLanesClearAllParallelAndPerpendicularRuns() {
        assertEquals(3f/16,2*BundleLayout.RADIUS);
        assertTrue(BundleLayout.COLLAR>=BundleLayout.RADIUS);
        for(int axis=0;axis<3;axis++) for(int bit : new int[]{1,2,8}) {
            float u=BundleLayout.offset(bit,axis);
            assertTrue(Math.abs(u)+BundleLayout.COLLAR<.5f);
            for(int other : new int[]{1,2,8}) if(other>bit)
                assertTrue(Math.abs(u-BundleLayout.offset(other,axis))>2*BundleLayout.COLLAR);
        }
    }
}
