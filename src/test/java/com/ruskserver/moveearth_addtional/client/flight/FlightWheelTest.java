package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.CockpitSettings;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightWheelTest {
    @Test void sectorsMatchDrawingAndReturnToCenter() {
        for (int mask=0;mask<32;mask++) {
            var layout = new FlightWheelLayout(mask);
            assertEquals(-1, layout.select(0,0));
            assertEquals(-1, layout.action(layout.count()));
            int slot=0;
            for (int action=0;action<5;action++) {
                if ((mask & (1<<action)) == 0) continue;
                assertEquals(action,layout.action(slot));
                for (int offset=-49;offset<=49;offset++) {
                    double a=(slot+offset/100.0)*layout.step();
                    assertEquals(slot,layout.select(80*Math.sin(a),-80*Math.cos(a)));
                    assertEquals(-1,layout.select(20*Math.sin(a),-20*Math.cos(a)));
                }
                slot++;
            }
            assertEquals(slot,layout.count());
        }
        assertEquals(-1,new FlightWheelLayout(0).select(55,66));
    }
    @Test void settingsPreserveOtherCockpitOptions() {
        for(int bits=0;bits<512;bits++) {
            var config=CockpitSettings.decode(bits);
            assertEquals(bits^1,config.toggle(true).encode());
            assertEquals((bits & ~6) | (config.autoLevel()?0:6), config.toggle(false).encode());
        }
    }
}
