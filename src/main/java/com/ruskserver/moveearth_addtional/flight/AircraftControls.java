package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Aircraft actuators never request altitude hold or reverse thrust. */
final class AircraftControls {
    private int throttle;
    private double manualBank;
    private double automaticBank;

    int throttle() { return throttle; }

    void updateThrottle(int input, boolean enabled) {
        throttle = enabled ? Math.clamp(throttle + input * 2, 0, 100) : 0;
    }

    double bank(int input, double yawError, CockpitSettings settings) {
        manualBank = FlightAttitude.bankTarget(manualBank, input);
        if (input == 0 && settings.returnRoll()) manualBank -= Math.clamp(manualBank, -1.5, 1.5);
        double target = input == 0 ? Math.clamp(yawError * .85, -32, 32) * settings.assist() / 100 : 0;
        automaticBank += Math.clamp(target - automaticBank, -2, 2);
        return Math.clamp(manualBank + automaticBank, -60, 60);
    }

    static float incidence(double forward, double vertical) {
        return (float)Math.toDegrees(Math.atan2(-vertical, Math.max(0.001, forward)));
    }

    static double authority(double forward, float incidence) {
        double speed = Math.clamp(forward / 12, 0, 1);
        return speed * speed * Math.clamp((45 - Math.abs(incidence)) / 25.0, 0, 1);
    }

    double[] outputs(List<FlightAllocator.Jet> jets, Vec3 forward, boolean braking) {
        double[] outputs = new double[jets.size()];
        if (braking || throttle == 0) return outputs;
        for (int i = 0; i < outputs.length; i++) {
            var jet = jets.get(i);
            if (jet.direction().dot(forward.x, forward.y, forward.z) > .999)
                outputs[i] = jet.thrustLimit() * jet.response().maneuverFraction * throttle / 100;
        }
        return outputs;
    }
}
