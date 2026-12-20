package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackLeveling {
    private TrackLeveling() { }

    public static boolean eligible(double groundDifference, double footDifference, double maximum) {
        return Double.isFinite(groundDifference) && Double.isFinite(footDifference)
                && groundDifference > 0.1 && groundDifference <= maximum
                && footDifference > 0.05 && footDifference <= maximum;
    }

    public static double demand(double gap, double maximum, double speed, double mass, double gravity,
                                double recoveryGain) {
        if (!Double.isFinite(gap) || !Double.isFinite(speed) || gap <= 0.05 || gap > maximum
                || recoveryGain <= 0) return 0;
        double targetSpeed = Math.min(1.5, gap * 2);
        double taper = TrackMath.clamp((gap - 0.05) / 0.3, 0, 1);
        return Math.max(0, mass * (gravity * taper + (targetSpeed - speed) * 6)) * recoveryGain;
    }
}
