package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.util.zip.GZIPInputStream;
import static org.junit.jupiter.api.Assertions.*;

class AirTdmTest {
    @Test void survivalAndTimeout() {
        assertNull(AirTdm.result(1, 4, false));
        assertEquals("赤チームの勝利", AirTdm.result(1, 0, false));
        assertEquals("青チームの勝利", AirTdm.result(1, 3, true));
        assertEquals("引き分け", AirTdm.result(1, 1, true));
        assertEquals("引き分け", AirTdm.result(0, 0, false));
    }

    @Test void mapUsesAHalfOpenBorderAndDoesNotTreatLowFlightAsVoid() {
        assertFalse(AirTdm.inVoid(-64, -64));
        assertTrue(AirTdm.inVoid(-64.01, -64));
        assertFalse(AirTdm.outside(new Vec3(-250, -10, 249.99)));
        assertTrue(AirTdm.outside(new Vec3(250, 90, 0)));
        assertTrue(AirTdm.outside(new Vec3(0, 90, -250.01)));
        assertTrue(AirTdm.outside(new Vec3(0, 310, 0)));
    }

    @Test void arenaAssetHasCompleteChunkRunsAndClearLaunchPads() throws Exception {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                getClass().getResourceAsStream(AirTdmMap.RESOURCE))))) {
            int total = 0;
            for (int i = 0; i < AirTdmMap.SIZE; i++) {
                for (int run; (run = in.readInt()) != 0;) {
                    int x = (i / 32 - 16) * 16 + (run >>> 28);
                    int z = (i % 32 - 16) * 16 + (run >>> 24 & 15);
                    int lo = run >>> 16 & 255, hi = run >>> 8 & 255;
                    assertTrue(x >= -250 && x < 250 && z >= -250 && z < 250);
                    assertTrue(lo < hi && hi <= 244 && (run & 255) > 0 && (run & 255) <= 22);
                    if (Math.abs(x) >= 176 && Math.abs(z) <= 64) assertTrue(hi + 32 <= 214 - 30);
                    total += hi - lo;
                }
            }
            assertEquals(-1, in.read());
            assertEquals(2594188, total);
        }
    }
}
