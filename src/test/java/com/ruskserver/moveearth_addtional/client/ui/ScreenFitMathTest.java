package com.ruskserver.moveearth_addtional.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenFitMathTest {
    // The market panel, 610 by 348, with the margins HubTabs.fit asks for.
    private static final int NEED_WIDTH = 618;
    private static final int NEED_HEIGHT = 360;

    @Test
    void aScreenThatFitsKeepsThePlayersScale() {
        assertEquals(3.0D, ScreenFitMath.scale(1920, 1080, 3, NEED_WIDTH, NEED_HEIGHT));
        assertEquals(2.0D, ScreenFitMath.scale(1920, 1080, 2, NEED_WIDTH, NEED_HEIGHT));
    }

    @Test
    void autoScaleOnA1080pScreenStepsDownOneWholeStep() {
        // Auto picks 4 at 1080p: 480 by 270, too small for the market; 3 fits exactly.
        assertEquals(3.0D, ScreenFitMath.scale(1920, 1080, 4, NEED_WIDTH, NEED_HEIGHT));
        assertEquals(4.0D, ScreenFitMath.scale(2560, 1440, 6, NEED_WIDTH, NEED_HEIGHT));
    }

    @Test
    void fractionalFitUsesWholePixels() {
        assertEquals(1.0D, ScreenFitMath.scale(1200, 700, 2, NEED_WIDTH, NEED_HEIGHT));
        assertEquals(1.0D, ScreenFitMath.scale(1280, 720, 3, 768, 452));
        for (int w = 640; w <= 3840; w += 37) {
            double scale = ScreenFitMath.scale(w, w * 9 / 16, 4, NEED_WIDTH, NEED_HEIGHT);
            assertEquals(Math.floor(scale), scale);
            assertTrue(scale >= 1 && scale <= 4);
            if (w >= NEED_WIDTH && w * 9 / 16 >= NEED_HEIGHT) {
                assertTrue(w / scale >= NEED_WIDTH);
                assertTrue((w * 9 / 16) / scale >= NEED_HEIGHT);
            }
        }
    }

    @Test
    void enlargedTextUsesWholePhysicalPixels() {
        assertEquals(1.0F, ScreenFitMath.textScale(1, 1.5F));
        assertEquals(1.5F, ScreenFitMath.textScale(2, 1.5F));
        assertEquals(4F / 3F, ScreenFitMath.textScale(3, 1.5F));
        assertEquals(1.0F, ScreenFitMath.textScale(1, .75F));
    }

    @Test
    void aTinyWindowStopsAtScaleOne() {
        assertEquals(1.0D, ScreenFitMath.scale(500, 300, 2, NEED_WIDTH, NEED_HEIGHT));
    }
}
