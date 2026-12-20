package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;

final class FlightDrag {
    // Apply assistance after saturation so coasting is also weaker at high speed.
    static Vec3 horizontalCommand(Vec3 front, Vec3 velocity, double target) {
        Vec3 heading = new Vec3(front.x,0,front.z);
        Vec3 axis = heading.normalize();
        Vec3 motion = new Vec3(velocity.x,0,velocity.z);
        double along = motion.dot(axis);
        Vec3 slip = motion.subtract(axis.scale(along));
        double forward = Math.clamp((target * heading.length() - along) * 1.25, -7, 7);
        double correction = Math.min(1.25, 7 / Math.max(1, slip.length()));
        Vec3 command = axis.scale(forward * (target == 0 ? .20 : 1))
                .subtract(slip.scale(correction * .30));
        return command.lengthSqr() > 49 ? command.normalize().scale(7) : command;
    }

    private static final double DRAG = .09;

    private FlightDrag() {}

    static double cruiseAssist(double thrust, double forwardSpeed) {
        double ramp = Math.clamp(forwardSpeed / 13.0, 0.0, 1.0);
        return 3.0 * thrust * ramp * ramp;
    }

    static double pressureFactor(double slopeU, double slopeV) {
        // A stepped hull retains some form drag even on long, shallow tapers.
        return .30 + .70 / (1 + slopeU * slopeU + slopeV * slopeV);
    }

    static double pressure(double speed, double factor) {
        return pressure(speed, factor, 1);
    }

    static double pressure(double speed, double factor, double density) {
        return -DRAG * density * factor * speed * Math.abs(speed);
    }

    static double impulseScale(double dissipatedPower, double response) {
        return dissipatedPower > 0 ? 1 / (1 + .05 * response / dissipatedPower) : 0;
    }
}
