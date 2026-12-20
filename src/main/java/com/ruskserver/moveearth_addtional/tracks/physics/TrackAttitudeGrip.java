package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackAttitudeGrip {
    private TrackAttitudeGrip() { }

    public static double angularAcceleration(double angleError, double angularSpeed,
                                             double dt, double grip) {
        if (!Double.isFinite(angleError) || !Double.isFinite(angularSpeed)
                || !Double.isFinite(dt) || !Double.isFinite(grip)
                || dt <= 0 || grip <= 0) return 0;
        double damping = -angularSpeed * -Math.expm1(-grip * dt) / dt;
        double spring = TrackMath.clamp(angleError, -0.3, 0.3) * grip * grip * 0.25;
        return damping + spring;
    }
}
