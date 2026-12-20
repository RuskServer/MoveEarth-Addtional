package com.ruskserver.moveearth_addtional.client.flight;

/** Linear gains and pitch ratios for the three continuously blended flight loops. */
final class FlightMix {
    record Voice(float gain, float pitch) {}
    record Cockpit(Voice engine, Voice wind, Voice buffet) {}

    static Voice engine(double load, boolean boosting) {
        float power = (float)Math.sqrt(Math.clamp(load, 0, 1));
        if (boosting) power = 1;
        return new Voice((boosting ? .68f : .50f) * power, .68f + .59f * power);
    }

    static double airspeed(boolean aircraft, double speed, double climb) {
        return aircraft ? speed : Math.hypot(speed, climb);
    }

    static Cockpit cockpit(boolean aircraft, double speed, double climb, double incidence, boolean stalled,
                            double load, boolean boosting) {
        // Airship telemetry reports horizontal speed. Aircraft telemetry already includes climb.
        double airspeed = airspeed(aircraft, speed, climb);
        float flow = (float)Math.clamp((airspeed - 2) / 32, 0, 1);
        double stress = aircraft ? Math.clamp((Math.abs(incidence) - 12) / 18, 0, 1) : 0;
        if (aircraft && stalled) stress = Math.max(stress, .65);
        stress *= Math.clamp((airspeed - 3) / 9, 0, 1);
        return new Cockpit(engine(load, boosting), new Voice((boosting ? .62f : .54f) * flow, .76f + .49f * flow - (boosting ? .14f : 0f)),
                new Voice((float)(.38 * stress), .83f + .27f * flow));
    }
}
