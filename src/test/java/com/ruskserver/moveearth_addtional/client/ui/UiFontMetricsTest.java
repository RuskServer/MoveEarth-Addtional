package com.ruskserver.moveearth_addtional.client.ui;

import java.awt.Font;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiFontMetricsTest {
    private UiFontMetrics metrics() throws Exception {
        try (var input = getClass().getResourceAsStream("/assets/moveearth_addtional/font/dotgothic16.ttf")) {
            assertNotNull(input);
            return new UiFontMetrics(Font.createFont(Font.TRUETYPE_FONT, input));
        }
    }

    @Test void mixedScriptsKeepTheSameBaselineAndFitTheExistingLine() throws Exception {
        var metrics = metrics();
        for (double scale : new double[]{1, 960.0/828, 1280.0/828, 2, 3, 4}) {
            var raster = metrics.at(scale);
            for (int cp : "国家Agjp、。".codePoints().toArray()) {
                var bounds = raster.bounds(cp);
                assertTrue(raster.baseline()+bounds.y >= -1, "top: "+cp+" at "+scale);
                assertTrue(raster.baseline()+bounds.y+bounds.height <= 9*scale+1, "bottom: "+cp+" at "+scale);
            }
            // Punctuation stays at the foot of the line instead of centering each glyph's ink.
            assertTrue(raster.bounds('、').y > raster.bounds('国').y);
            assertTrue(raster.bounds('g').getMaxY() > raster.bounds('A').getMaxY());
        }
    }

    @Test void spacingComesFromTheFontIncludingNarrowLettersAndSpaces() throws Exception {
        var metrics = metrics();
        for (double scale : new double[]{1, 1280.0/828, 2, 3}) {
            var raster = metrics.at(scale);
            assertTrue(raster.advance('国') > raster.advance('A'));
            assertTrue(raster.advance(' ') > 0);
            float total = 0;
            String sample = "国家 ABC 123、。";
            for (int cp : sample.codePoints().toArray()) total += raster.advance(cp);
            var vector = raster.font().createGlyphVector(UiFontMetrics.CONTEXT, sample);
            assertEquals(vector.getGlyphPosition(vector.getNumGlyphs()).getX(), total, .001);
        }
    }
}
