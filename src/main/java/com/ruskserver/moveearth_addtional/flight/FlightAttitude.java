package com.ruskserver.moveearth_addtional.flight;

import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class FlightAttitude {
    private static final double MAX_BANK = 35;
    private static final double BANK_PER_TICK = 1.75;

    private FlightAttitude() {}

    public static final float MAX_PITCH = 55;

    static Quaterniond target(double heading, double pitch, double bank, double cockpitFacing) {
        return new Quaterniond().rotationY(-Math.toRadians(heading))
                .rotateX(Math.toRadians(pitch))
                .rotateZ(Math.toRadians(bank))
                .rotateY(Math.toRadians(cockpitFacing));
    }

    static double turnGain(double radiusSquared) {
        return 3 / Math.sqrt(Math.max(9, radiusSquared));
    }

    static double bankTarget(double bank, int input) {
        return Math.clamp(bank + input * BANK_PER_TICK, -MAX_BANK, MAX_BANK);
    }

    static Vector3d angularError(Quaterniond error) {
        double sign = error.w < 0 ? -1 : 1;
        var axis = new Vector3d(error.x * sign, error.y * sign, error.z * sign);
        double sin = axis.length();
        return sin < 1e-8 ? new Vector3d() : axis.mul(2 * Math.atan2(sin, Math.abs(error.w)) / sin);
    }
}
