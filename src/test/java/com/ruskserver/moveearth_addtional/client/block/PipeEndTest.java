package com.ruskserver.moveearth_addtional.client.block;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PipeEndTest {
    @Test void disconnectedCapsShareAPlaneRegardlessOfModelLength() {
        for(float length:new float[]{9.5f/16,9.535f/16}) {
            assertEquals(.75f,PipeEnd.fit(length,0,length,true,false));
            assertEquals(0f,PipeEnd.fit(0,0,length,true,false));
            assertEquals(.25f,PipeEnd.fit(1-length,1-length,1,false,true));
            assertEquals(1f,PipeEnd.fit(1,1-length,1,false,true));
        }
    }
    @Test void isolatedLanesAndThroughRuns() {
        for(float inset:new float[]{1.765f/16,6.5f/16}) {
            assertEquals(.25f,PipeEnd.fit(inset,inset,1-inset,false,false));
            assertEquals(.75f,PipeEnd.fit(1-inset,inset,1-inset,false,false));
            assertEquals(inset,PipeEnd.fit(inset,0,1,true,true));
        }
    }
}
