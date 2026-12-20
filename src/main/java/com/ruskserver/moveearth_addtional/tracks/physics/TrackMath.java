package com.ruskserver.moveearth_addtional.tracks.physics;

import com.ruskserver.moveearth_addtional.tracks.TrackSize;

public final class TrackMath {
    private TrackMath() { }

    public static double recoveryGain(double upright, double tumbleSpeed) {
        if (!Double.isFinite(upright) || !Double.isFinite(tumbleSpeed)) return 0;
        double attitude = smooth((upright - 0.15) / 0.5);
        double rotation = 1 - smooth((Math.abs(tumbleSpeed) - 1) / 2);
        return attitude * rotation;
    }

    private static double smooth(double value) {
        double bounded = clamp(value, 0, 1);
        return bounded * bounded * (3 - 2 * bounded);
    }

    public static double clamp(double value, double minimum, double maximum) {
        if (!Double.isFinite(value)) return minimum;
        return Math.max(minimum, Math.min(maximum, value));
    }

    public static double speed(double rpm, double radius, double speedScale) {
        return rpm * Math.PI / 30.0 * radius * speedScale;
    }

    public static double forceLimit(double allocatedSU, double rpm, TrackSize size,
                                    double powerPerSU, double maxTorque, double speedScale) {
        if (Math.abs(rpm) < 0.01 || allocatedSU <= 0) return 0;
        double angularSpeed = Math.max(0.05, Math.abs(rpm) * Math.PI / 30.0 * speedScale);
        return Math.min(maxTorque * size.torque, allocatedSU * powerPerSU / angularSpeed)
                / size.radius(true);
    }

    public static double available(double capacity, double totalStress, double ownStress,
                                   double newBaseStress, double reserveFraction) {
        return Math.max(0, capacity * (1 - reserveFraction)
                - Math.max(0, totalStress - ownStress) - newBaseStress);
    }

    public static double forceAtSpeed(double power, double speed, double radius, double torque) {
        if (!Double.isFinite(power) || !Double.isFinite(speed) || !Double.isFinite(radius)
                || !Double.isFinite(torque) || power <= 0 || radius <= 0 || torque <= 0) return 0;
        return Math.min(torque / radius, power / Math.max(0.25, Math.abs(speed)));
    }

    public static double acceleratedSpeed(double current, double target, double mass, double forceLimit,
                                          double response, double dt) {
        if (!Double.isFinite(current) || !Double.isFinite(target) || !Double.isFinite(mass)
                || !Double.isFinite(forceLimit) || !Double.isFinite(response) || !Double.isFinite(dt)
                || mass <= 0 || forceLimit <= 0 || response <= 0 || dt <= 0) return current;
        double change = clamp((target - current) * response, -forceLimit / mass, forceLimit / mass) * dt;
        return current + clamp(change, Math.min(0, target - current), Math.max(0, target - current));
    }

    public static double support(double massShare, double gravity, double compression,
                                 double normalSpeed, double frequency, double maximum) {
        return clamp(massShare * (gravity + frequency * frequency * compression
                - 2 * frequency * normalSpeed), 0, maximum);
    }

    public static double tractionLimit(double support, double grip, double massShare,
                                       double gravity, double maximumAccelerationG) {
        if (!Double.isFinite(support) || !Double.isFinite(grip) || !Double.isFinite(massShare)
                || !Double.isFinite(gravity) || !Double.isFinite(maximumAccelerationG)) return 0;
        return Math.min(Math.max(0, support * grip),
                Math.max(0, massShare * gravity * maximumAccelerationG));
    }
}
