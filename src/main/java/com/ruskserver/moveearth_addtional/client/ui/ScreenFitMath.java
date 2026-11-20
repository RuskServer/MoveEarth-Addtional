package com.ruskserver.moveearth_addtional.client.ui;

/** Pixel-aligned GUI scaling shared by fitted screens. */
public final class ScreenFitMath {
    private ScreenFitMath() { }

    /** Largest integer scale that fits, capped by the user's setting. Below 1x, keep 1x. */
    public static double scale(int windowWidth, int windowHeight, int normal, int needWidth, int needHeight) {
        double fit = Math.min(Math.max(1, normal), Math.min(windowWidth / (double) Math.max(1, needWidth),
                windowHeight / (double) Math.max(1, needHeight)));
        return Math.max(1.0D, Math.floor(fit));
    }

    /** Quantize enlarged labels to whole physical pixels without enlarging beyond their bounds.
     * Never shrink glyphs below one physical pixel per font pixel.
     */
    public static float textScale(double guiScale, float requested) {
        double base = Math.max(1.0D, guiScale);
        return (float) (Math.max(1.0D, Math.floor(base * requested + 1.0E-6D)) / base);
    }
}
