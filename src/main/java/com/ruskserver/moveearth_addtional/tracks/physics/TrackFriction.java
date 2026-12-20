package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackFriction {
    private TrackFriction() { }

    public static double holdBlend(boolean idle, double surfaceSpeed) {
        if (!idle || !Double.isFinite(surfaceSpeed)) return 0;
        double fraction = TrackMath.clamp((Math.abs(surfaceSpeed) - 0.05) / 0.2, 0, 1);
        return 1 - fraction * fraction * (3 - 2 * fraction);
    }

    public static double force(double speed, double gravityAlongSurface, double mass,
                               double response, double hold, double dt, double limit) {
        if (!Double.isFinite(dt) || dt <= 0 || !Double.isFinite(speed)
                || !Double.isFinite(gravityAlongSurface) || mass <= 0 || limit <= 0) return 0;
        double holdingResponse = Math.min(-Math.expm1(-24 * dt), 0.25) / dt;
        double damping = response + (holdingResponse - response) * hold;
        return TrackMath.clamp(-mass * (speed * damping + gravityAlongSurface * hold), -limit, limit);
    }
}
