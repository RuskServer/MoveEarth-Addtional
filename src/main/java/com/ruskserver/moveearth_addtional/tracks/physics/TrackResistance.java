package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackResistance {
    private TrackResistance() { }

    public static double powerAcceleration(double power, double mass, double speed, double resistance,
                                           double standard, double referenceSpeed) {
        if (!Double.isFinite(power) || !Double.isFinite(mass) || !Double.isFinite(speed)
                || !Double.isFinite(resistance) || !Double.isFinite(standard) || !Double.isFinite(referenceSpeed)
                || power <= 0 || mass <= 0 || standard <= 0 || referenceSpeed <= 0) return 0;
        double remainingPower = Math.max(0, power - Math.abs(resistance) * Math.max(0.25, Math.abs(speed)));
        double available = remainingPower / Math.max(referenceSpeed, Math.abs(speed));
        double ratio = available / mass / standard;
        return standard * Math.min(2, Math.sqrt(ratio));
    }

    public static double force(double speed, double mass, double gravity, double rolling,
                               double speedDrag, double dt) {
        if (!Double.isFinite(speed) || !Double.isFinite(mass) || !Double.isFinite(gravity)
                || !Double.isFinite(rolling) || !Double.isFinite(speedDrag) || !Double.isFinite(dt)
                || mass <= 0 || dt <= 0) return 0;
        double magnitude = mass * (Math.max(0, gravity) * Math.max(0, rolling)
                * Math.tanh(Math.abs(speed) / 0.25) + Math.max(0, speedDrag) * speed * speed);
        return Math.copySign(Math.min(magnitude, mass * Math.abs(speed) / dt), speed);
    }

    public static double motorForce(double current, double target, double mass, double limit,
                                    double response, double resistance, double dt) {
        return motorForce(current, target, mass, limit, response, Double.MAX_VALUE, resistance, dt);
    }

    public static double requestedForce(double current, double target, double mass,
                                        double response, double acceleration, double resistance, double dt) {
        if (dt <= 0) return 0;
        boolean speedingUp = current * target >= 0 && Math.abs(target) > Math.abs(current);
        double force = speedingUp ? Math.min(Double.MAX_VALUE, mass * acceleration) : Double.MAX_VALUE;
        double next = TrackMath.acceleratedSpeed(current, target, mass, force, response, dt);
        if (current * next < 0) next = 0;
        return (next - current) * mass / dt + resistance;
    }

    public static double motorForce(double current, double target, double mass, double limit,
                                    double response, double acceleration, double resistance, double dt) {
        return TrackMath.clamp(requestedForce(current, target, mass, response, acceleration, resistance, dt),
                -limit, limit);
    }

    public static double gearedTorque(double structuralTorque, double targetSpeed, double referenceSpeed) {
        return structuralTorque * TrackMath.clamp(referenceSpeed / Math.max(0.25, Math.abs(targetSpeed)), 0, 1);
    }
}
