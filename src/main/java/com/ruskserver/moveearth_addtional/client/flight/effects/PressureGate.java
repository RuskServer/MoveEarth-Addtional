package com.ruskserver.moveearth_addtional.client.flight.effects;

/** Speeds are gameplay metres per second, not a physical Mach number. */
final class PressureGate {
    private boolean armed;
    private int cooldown;

    boolean sample(double speed) {
        if (cooldown > 0) cooldown--;
        if (speed <= 34) armed = true;
        if (!armed || speed < 40) return false;
        armed = false;
        if (cooldown > 0) return false;
        cooldown = 60;
        return true;
    }
}
