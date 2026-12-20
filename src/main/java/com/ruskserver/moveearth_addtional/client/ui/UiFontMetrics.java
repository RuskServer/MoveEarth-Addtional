package com.ruskserver.moveearth_addtional.client.ui;

import java.awt.Font;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;

/** Shared physical-pixel measurements for both UI layout and rasterization. */
final class UiFontMetrics {
    static final FontRenderContext CONTEXT = new FontRenderContext(null, false, false);
    private final Font face;
    private final java.util.Map<Double, Raster> rasters = new java.util.HashMap<>();

    UiFontMetrics(Font face) { this.face = face; }

    Raster at(double scale) {
        Raster cached = rasters.get(scale);
        if (cached != null) return cached;
        // A nine-unit em gives this face an approximately eight-unit visible body,
        // leaving the existing nine-unit UI line intact.
        Font font = face.deriveFont((float)Math.max(1, Math.round(9 * scale)));
        Rectangle body = font.createGlyphVector(CONTEXT, "国Ag").getPixelBounds(CONTEXT, 0, 0);
        float baseline = (float)Math.rint((9 * scale - body.height) / 2 - body.y);
        Raster raster = new Raster(font, baseline);
        if (rasters.size() >= 64) rasters.clear();
        rasters.put(scale, raster);
        return raster;
    }

    record Raster(Font font, float baseline) {
        GlyphVector vector(int codepoint) {
            return font.createGlyphVector(CONTEXT, new String(Character.toChars(codepoint)));
        }
        float advance(int codepoint) {
            var vector = vector(codepoint);
            return (float)vector.getGlyphPosition(vector.getNumGlyphs()).getX();
        }
        Rectangle bounds(int codepoint) { return vector(codepoint).getPixelBounds(CONTEXT, 0, 0); }
    }
}
