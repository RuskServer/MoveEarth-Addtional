package com.ruskserver.moveearth_addtional.industry;

import static com.ruskserver.moveearth_addtional.industry.UtilityLines.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class UtilityLinesTest {
    @Test void aMergeConsumesExactlyOneMissingLine() {
        for (int mask=1;mask<=PIPE_MASK;mask++) {
            if ((mask & POWER)!=0) continue;
            assertFalse(addsOne(mask,mask|POWER));
            for (int bit : new int[]{STEAM,WATER,POWER,CHEMICAL}) {
                assertEquals(bit!=POWER && (mask&bit)==0,addsOne(mask,mask|bit));
                assertFalse(addsOne(mask,mask&~bit));
            }
        }
        assertFalse(addsOne(0,POWER));
        assertFalse(addsOne(STEAM,STEAM|WATER|POWER));
        assertFalse(addsOne(PIPE_MASK,31));
    }
    @Test void fluidNetworksStaySeparate() {
        for (int bit : new int[]{STEAM,WATER,POWER,CHEMICAL}) {
            assertEquals(bit==WATER,accepts(bit,true));
            assertEquals(bit==CHEMICAL,accepts(bit,false));
        }
    }

    @Test void reelsExposeOnlyTheSelectedService() {
        assertEquals(STEAM, serviceLines(false, true, true));
        assertEquals(WATER | CHEMICAL, serviceLines(false, true, false));
        assertEquals(WATER | CHEMICAL, serviceLines(false, false, true));
        assertEquals(WATER | CHEMICAL | STEAM, serviceLines(false, false, false));
        for (boolean reel : new boolean[]{true,false}) {
            for (boolean intake : new boolean[]{true,false}) {
                assertEquals(POWER, serviceLines(true,reel,intake));
            }
        }
    }
}
