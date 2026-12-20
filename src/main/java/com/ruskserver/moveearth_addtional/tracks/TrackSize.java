package com.ruskserver.moveearth_addtional.tracks;

import java.util.Locale;

public enum TrackSize {
    SMALL(0.75, 0.5, 0.65, 0.65, 2),
    MEDIUM(1.0, 1.0, 1.0, 1.0, 2),
    LARGE(1.5, 2.0, 2.25, 1.75, 3);

    public final double scale;
    public final double stress;
    public final double torque;
    public final double support;
    public final int maxGap;

    TrackSize(double scale, double stress, double torque, double support, int maxGap) {
        this.scale = scale;
        this.stress = stress;
        this.torque = torque;
        this.support = support;
        this.maxGap = maxGap;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public double radius(boolean end) { return (end ? 0.55 : 0.48) * scale; }
    public double travel() { return 0.35 * scale; }
    public double restOffset(boolean end) { return end ? 0 : -1; }
    public double halfWidth() { return 0.52 * scale; }
    public double beltThickness() { return 0.12 * scale; }
}
