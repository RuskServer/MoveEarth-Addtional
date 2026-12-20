package com.ruskserver.moveearth_addtional.tracks.physics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackResistanceTest {
    @Test
    void sparePowerMassAndSpeedSetAccelerationWithSafeLaunchAndCeiling() {
        assertEquals(3, TrackResistance.powerAcceleration(24000, 1000, 0, 0, 3, 8), 1e-9);
        assertEquals(1.5, TrackResistance.powerAcceleration(6000, 1000, 0, 0, 3, 8), 1e-9);
        assertEquals(6, TrackResistance.powerAcceleration(96000, 1000, 0, 0, 3, 8), 1e-9);
        assertEquals(6, TrackResistance.powerAcceleration(960000, 1000, 0, 0, 3, 8), 1e-9);
        assertTrue(TrackResistance.powerAcceleration(24000, 2000, 0, 0, 3, 8) < 3);
        assertTrue(TrackResistance.powerAcceleration(24000, 1000, 16, 0, 3, 8) < 3);
        assertEquals(TrackResistance.powerAcceleration(24000, 1000, 16, 0, 3, 8),
                TrackResistance.powerAcceleration(24000, 1000, -16, 0, 3, 8));
        assertEquals(0, TrackResistance.powerAcceleration(0, 1000, 0, 0, 3, 8));
        assertEquals(0, TrackResistance.powerAcceleration(24000, 1000, 8, 3000, 3, 8));
        assertEquals(0, TrackResistance.powerAcceleration(Double.NaN, 1000, 8, 0, 3, 8));
    }

    @Test
    void accelerationIsCappedWithoutWeakeningBrakesOrCruise() {
        assertEquals(3000, TrackResistance.motorForce(0, 20, 1000, 100000, 3, 3, 0, 0.05), 1e-9);
        assertEquals(-3000, TrackResistance.motorForce(0, -20, 1000, 100000, 3, 3, 0, 0.05), 1e-9);
        assertEquals(-30000, TrackResistance.motorForce(10, 0, 1000, 100000, 3, 3, 0, 0.05), 1e-9);
        assertEquals(350, TrackResistance.motorForce(20, 20, 1000, 100000, 3, 3, 350, 0.05), 1e-9);
        assertEquals(1000, TrackResistance.motorForce(0, 20, 1000, 1000, 3, 3, 0, 0.05), 1e-9);
        assertEquals(-2000, TrackResistance.motorForce(0.1, -20, 1000, 100000, 100, 3, 0, 0.05), 1e-9);
    }

    @Test
    void resistanceDependsOnMassAndSpeedWithoutReversingCoasting() {
        double force = TrackResistance.force(10, 1000, 10, 0.015, 0.002, 0.05);
        assertEquals(350, force, 1e-9);
        assertEquals(force * 2, TrackResistance.force(10, 2000, 10, 0.015, 0.002, 0.05), 1e-9);
        assertEquals(-force, TrackResistance.force(-10, 1000, 10, 0.015, 0.002, 0.05), 1e-9);
        assertEquals(0, TrackResistance.force(0, 1000, 10, 0.015, 0.002, 0.05));
        assertTrue(TrackResistance.force(0.001, 1000, 10, 1, 1, 1) <= 1);
    }

    @Test
    void insufficientPowerSettlesBelowTargetWhileMorePowerReachesCruise() {
        double limited = cruise(1000, 1000, 20);
        assertTrue(limited > 1 && limited < 10);
        assertTrue(cruise(2000, 1000, 20) < limited);
        assertTrue(cruise(1000, 2000, 20) > limited);
        assertEquals(20, cruise(1000, 30000, 20), 1e-6);
        assertEquals(-limited, cruise(1000, 1000, -20), 1e-6);
    }

    @Test
    void gearingPreservesLowSpeedTorqueAndReducesHighSpeedTorque() {
        assertEquals(1000, TrackResistance.gearedTorque(1000, 4, 8));
        assertEquals(500, TrackResistance.gearedTorque(1000, 16, 8));
        assertEquals(500, TrackResistance.gearedTorque(1000, -16, 8));
    }

    private static double cruise(double mass, double power, double target) {
        double speed = 0;
        double dt = 0.05;
        for (int tick = 0; tick < 6000; tick++) {
            double resistance = TrackResistance.force(speed, mass, 10, 0.015, 0.002, dt);
            double limit = TrackMath.forceAtSpeed(power, speed, 0.55, 120000);
            double acceleration = TrackResistance.powerAcceleration(power, mass, speed, resistance, 3, 8);
            double motor = TrackResistance.motorForce(speed, target, mass, limit, 3, acceleration, resistance, dt);
            speed += (motor - resistance) / mass * dt;
        }
        return speed;
    }
}
