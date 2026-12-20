package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackParking {
    private double forwardOffset;
    private double lateralOffset;
    private Object ground;

    public void reset() {
        forwardOffset = 0;
        lateralOffset = 0;
        ground = null;
    }

    public void update(boolean idle, double forwardSpeed, double lateralSpeed, double dt, Object surface) {
        if (!idle || !Double.isFinite(dt) || dt <= 0 || !Double.isFinite(forwardSpeed)
                || !Double.isFinite(lateralSpeed) || Math.hypot(forwardSpeed, lateralSpeed) >= 0.25) {
            reset();
            return;
        }
        if (!java.util.Objects.equals(ground, surface)) reset();
        ground = surface;
        forwardOffset = TrackMath.clamp(forwardOffset + forwardSpeed * dt, -0.05, 0.05);
        lateralOffset = TrackMath.clamp(lateralOffset + lateralSpeed * dt, -0.05, 0.05);
    }

    public double forwardCorrection() { return forwardOffset * 144; }
    public double lateralCorrection() { return lateralOffset * 144; }
}
