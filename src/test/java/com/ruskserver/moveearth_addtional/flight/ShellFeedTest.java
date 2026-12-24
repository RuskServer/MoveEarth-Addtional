package com.ruskserver.moveearth_addtional.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShellFeedTest {
    @Test void onlySmallMagazinesAndBeltsBypassHoists() {
        for (int bore : new int[]{20,40,41,150,460}) for (int feed=0;feed<=2;feed++) {
            var gun = new CannonDesign(bore,120,6,50,feed==0?1:2,feed,1,0,0,false);
            assertEquals(bore<=40 && feed!=0,gun.directFeed());
        }
    }

    @Test void hoistRoundsUpToWholeTicks() {
        assertEquals(17, ShellHoist.travelTicks(41));
        assertEquals(20, ShellHoist.travelTicks(50));
        assertEquals(100, ShellHoist.travelTicks(250));
        assertEquals(184, ShellHoist.travelTicks(460));
    }
}
