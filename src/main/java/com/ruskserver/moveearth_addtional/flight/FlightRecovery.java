package com.ruskserver.moveearth_addtional.flight;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Per-seat recovery state. All axes and angular rates are in world space. */
final class FlightRecovery {
    private static final double ALTITUDE_RELEASE = blend(35);
    private boolean catchingAltitude;
    private double brakeAssist;
    double assist() { return catchingAltitude ? Math.max(.45, brakeAssist) : brakeAssist; }

    static double priority(Quaterniond error) {
        // A pure change of heading rotates about world Y, including on a banked ship.
        double tilt = 2 * Math.atan2(Math.hypot(error.x, error.z), Math.hypot(error.w, error.y));
        return blend(Math.toDegrees(tilt));
    }

    private static double blend(double degrees) {
        double t = Math.clamp((degrees - 15) / 45, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static Vector3d rotationError(Quaterniond error, double recovery) {
        Vector3d full = FlightAttitude.angularError(error);
        if (recovery == 0) return full;
        // Factor out the world-Y twist first. Restore heading as the tilt settles.
        double twist = Math.hypot(error.w, error.y);
        if (twist < 1e-8) return full;
        double x = (error.w * error.x - error.y * error.z) / twist;
        double z = (error.w * error.z + error.y * error.x) / twist;
        double length = Math.hypot(x, z);
        if (length < 1e-8) return full;
        double scale = 2 * Math.atan2(length, twist) / length;
        return full.lerp(new Vector3d(x * scale, 0, z * scale), recovery);
    }

    double altitude(double target, double height, double speed, boolean manual, double recovery) {
        // Track the falling hull until vertical braking has actually arrested the descent.
        if (recovery >= ALTITUDE_RELEASE) catchingAltitude = true;
        if (catchingAltitude) {
            if (recovery == 0 && (manual || Math.abs(speed) < .35)) catchingAltitude = false;
            return height;
        }
        return manual || !Double.isFinite(target) ? height : target;
    }

    Vector3d acceleration(Vector3d error, Vector3d velocity, double gain, double recovery, int rampTicks) {
        // Keep braking through the last few degrees, then decay over two seconds at 20 TPS.
        brakeAssist = Math.max(Math.min(1, recovery * 3), brakeAssist - .025);
        double limit = 5 * gain;
        double distance = error.length();
        double closing = distance > 1e-8 ? Math.max(0, velocity.dot(error) / distance) : 0;
        // Reserve stopping distance plus the delay while differential thrust reverses.
        // Allow 1.6 ramp periods at 20 TPS and assume at most 1.2 rad/s² braking.
        double stop = closing * (.08 * rampTicks + closing / (2 * Math.min(limit, 1.2)));
        double spring = distance > 1e-8 ? 1 - brakeAssist * Math.min(1, stop / distance) : 1;
        Vector3d request = new Vector3d(error).mul(6.5 * gain * spring)
                .fma(-3.8 * Math.sqrt(gain), velocity);
        return request.lengthSquared() > limit * limit ? request.normalize(limit) : request;
    }
}
