package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackStraightStabilizer {
    private TrackStraightStabilizer() { }

    public static boolean straightInput(double firstSpeed, double secondSpeed) {
        return Double.isFinite(firstSpeed) && Double.isFinite(secondSpeed)
                && Math.abs(firstSpeed) > 0.01 && Math.abs(secondSpeed) > 0.01
                && Math.signum(firstSpeed) == Math.signum(secondSpeed)
                && Math.abs(firstSpeed - secondSpeed) <= 0.01;
    }

    public static double correction(double mass, double trackSpacing, double wheelBase,
                                    double yawSpeed, double leverDifference, double dt,
                                    double maxForce, double recoveryGain, double damping) {
        if (!Double.isFinite(mass) || !Double.isFinite(trackSpacing) || !Double.isFinite(wheelBase)
                || !Double.isFinite(yawSpeed) || !Double.isFinite(leverDifference)
                || !Double.isFinite(dt) || !Double.isFinite(maxForce) || mass <= 0
                || trackSpacing < 0.5 || Math.abs(leverDifference) < 0.5
                || dt <= 0 || maxForce <= 0 || recoveryGain <= 0 || damping <= 0) return 0;
        double inertia = mass * (trackSpacing * trackSpacing + wheelBase * wheelBase) / 12;
        double requested = -yawSpeed * inertia * -Math.expm1(-damping * dt)
                / (leverDifference * dt) * recoveryGain;
        return TrackMath.clamp(requested, -maxForce, maxForce);
    }

    public static double headingCorrection(double mass, double trackSpacing, double wheelBase,
                                           double yawSpeed, double headingError, double headingGrip,
                                           double leverDifference, double dt, double maxForce,
                                           double recoveryGain, double damping) {
        if (!Double.isFinite(headingError) || !Double.isFinite(headingGrip)) return 0;
        double effectiveYawSpeed = yawSpeed + TrackMath.clamp(headingError, -0.35, 0.35)
                * Math.max(0, headingGrip);
        return correction(mass, trackSpacing, wheelBase, effectiveYawSpeed, leverDifference,
                dt, maxForce, recoveryGain, damping);
    }
}
