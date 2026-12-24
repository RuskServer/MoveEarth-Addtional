package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;

final class FlightDrag {
    // Apply assistance after saturation so coasting is also weaker at high speed.
    static Vec3 lateralCorrection(Vec3 front, Vec3 velocity) {
        Vec3 axis = new Vec3(front.x, 0, front.z).normalize();
        Vec3 motion = new Vec3(velocity.x, 0, velocity.z);
        Vec3 slip = motion.subtract(axis.scale(motion.dot(axis)));
        return slip.scale(-.30 * Math.min(1.25, 7 / Math.max(1, slip.length())));
    }

    static Vec3 horizontalCommand(Vec3 front, Vec3 velocity, double target) {
        Vec3 heading = new Vec3(front.x,0,front.z);
        Vec3 axis = heading.normalize();
        Vec3 motion = new Vec3(velocity.x,0,velocity.z);
        double along = motion.dot(axis);
        double forward = Math.clamp((target * heading.length() - along) * 1.25, -7, 7);
        Vec3 command = axis.scale(forward * (target == 0 ? .20 : 1))
                .add(lateralCorrection(front, velocity));
        return command.lengthSqr() > 49 ? command.normalize().scale(7) : command;
    }

    private static final double DRAG = .09;

    private FlightDrag() {}

    // Extra horizontal resistance only. The base panels still determine torque and fatigue.
    static double extraResistance(double speed, double mass, boolean boosting) {
        double excess = Math.max(0, speed - 20);
        double heavy = Math.clamp((mass - 1000) / 8000, 0, 1);
        return (.0014 + .0035 * heavy) * excess * excess * (boosting ? .15 : 1);
    }

    static Vec3 highSpeedDrag(Vec3 velocity, Vec3 panelForce, double mass, boolean boosting) {
        return highSpeedDrag(velocity, panelForce, mass, boosting, 1);
    }

    static Vec3 highSpeedDrag(Vec3 velocity, Vec3 panelForce, double mass, boolean boosting, double shape) {
        double speed = velocity.horizontalDistance();
        if (speed <= 20 || mass <= 0) return Vec3.ZERO;
        Vec3 heading = new Vec3(velocity.x / speed, 0, velocity.z / speed);
        double resistance = -panelForce.dot(heading);
        if (resistance <= 0) return Vec3.ZERO;
        // Limit the combined drag impulse to avoid reversing a light craft in one tick.
        double room = Math.max(0, mass * speed * 20 - resistance);
        double blend = Math.clamp((speed - 20) / 10, 0, 1);
        double multiplier = (1 + (shape - 1) * blend) * (1 + extraResistance(speed, mass, boosting));
        return heading.scale(-Math.min(room, resistance * (multiplier - 1)));
    }

    static Vec3 largeDriveLoss(Vec3 velocity, Vec3 drive) {
        double speed = velocity.horizontalDistance();
        if (speed <= 20) return Vec3.ZERO;
        Vec3 heading = new Vec3(velocity.x / speed, 0, velocity.z / speed);
        double fraction = .08 * Math.clamp((speed - 20) / 10, 0, 1);
        return heading.scale(-fraction * Math.max(0, drive.dot(heading)));
    }

    static double cruiseAssist(double thrust, double forwardSpeed) {
        double ramp = Math.clamp(forwardSpeed / 13.0, 0.0, 1.0);
        return 3.0 * thrust * ramp * ramp;
    }

    static double formFactor(double slopeSquared) {
        return .15 + 1.15 / (1 + 1.30 * slopeSquared + .04 * slopeSquared * (slopeSquared - 1));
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
