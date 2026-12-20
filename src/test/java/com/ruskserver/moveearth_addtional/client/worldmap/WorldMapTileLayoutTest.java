package com.ruskserver.moveearth_addtional.client.worldmap;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class WorldMapTileLayoutTest {
    @Test void visibleTilesFitCacheAtEverySupportedZoomAndScreenSize() {
        for (int width : new int[]{320, 640, 1280, 1920, 3840}) {
            for (int height : new int[]{240, 720, 2160}) {
                for (double scale = 0.045; scale <= 8; scale *= 1.25) {
                    int detail = WorldMapTileLayout.detail(scale, width, height, 8, 128);
                    double span = (1 << detail) * scale * 32;
                    long columns = (long) Math.ceil(width / span) + 1;
                    long rows = (long) Math.ceil(height / span) + 1;
                    assertTrue(columns * rows <= 128, "Visible tiles exceed cache at " + width + " x " + height);
                }
            }
        }
    }

    @Test void closeZoomRetainsSingleBlockResolutionWhenItFits() {
        assertEquals(0, WorldMapTileLayout.detail(8, 1280, 720, 8, 128));
    }
}
