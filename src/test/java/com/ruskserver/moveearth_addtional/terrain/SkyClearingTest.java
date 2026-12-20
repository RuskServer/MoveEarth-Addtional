package com.ruskserver.moveearth_addtional.terrain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyClearingTest {
    @Test void reservedPadsKeepTheirWorkingAreaAndRegainNaturalEdges() {
        int restored = 0, retained = 0;
        for (var pad : SkyPlantSites.SkyPad.load()) {
            int x = pad.x()*4+2, z = pad.z()*4+2;
            for (int i=-10;i<10;i++) for(int j=-10;j<10;j++) {
                boolean open = SkyPlantSites.Fringe.openBiome(x+i,z+j);
                if (i>=-6 && i<6 && j>=-6 && j<6) assertTrue(open);
                else if (open) retained++;
                else restored++;
            }
        }
        assertTrue(restored > 0 && retained > 0);
        assertFalse(SkyPlantSites.Fringe.openBiome(-2049,0));
        assertFalse(SkyPlantSites.Fringe.openBiome(0,2048));
        System.out.println("Fringe cells restored="+restored+" retained="+retained);
    }
}
