package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackLoadDisplay {
    private TrackLoadDisplay() { }

    public static double coverage(double available, double required) {
        if (!Double.isFinite(available) || !Double.isFinite(required) || required < 0.01) return -1;
        return Math.min(999, Math.max(0, available) / required * 100);
    }
}
