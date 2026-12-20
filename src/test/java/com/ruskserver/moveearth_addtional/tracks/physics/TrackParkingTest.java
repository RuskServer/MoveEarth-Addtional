package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackParkingTest {
    @Test
    void constantDisturbanceDoesNotLeaveSteadyCreep() {
        for (double dt : new double[]{0.005, 0.01, 0.05}) {
            TrackParking parking = new TrackParking();
            double speed = 0;
            double displacement = 0;
            for (int step = 0; step < Math.round(5 / dt); step++) {
                parking.update(true, 0, speed, dt, null);
                double force = TrackFriction.force(speed, parking.lateralCorrection(), 1000, 4, 1, dt, 30000);
                speed += (force / 1000 + 0.3) * dt;
                displacement += speed * dt;
            }
            assertEquals(0, speed, 1e-5);
            assertTrue(Math.abs(displacement) < 0.005);
            assertEquals(0.3, parking.lateralCorrection(), 1e-3);
        }
    }

    @Test
    void driveAndLossOfContactClearTheStoredCorrection() {
        TrackParking parking = new TrackParking();
        parking.update(true, 0.01, 0.02, 0.1, null);
        assertTrue(parking.lateralCorrection() > 0);
        parking.update(false, 0, 0, 0.1, null);
        assertEquals(0, parking.forwardCorrection());
        assertEquals(0, parking.lateralCorrection());
        parking.update(true, 0, 0.02, 0.1, null);
        parking.reset();
        assertEquals(0, parking.lateralCorrection());
    }

    @Test
    void changingGroundDoesNotReuseOldAnchor() {
        TrackParking parking = new TrackParking();
        Object platform = new Object();
        parking.update(true, 0, 0.02, 0.1, platform);
        parking.update(true, 0, 0, 0.1, null);
        assertEquals(0, parking.lateralCorrection());
        parking.update(true, 0, 0.02, 0.1, null);
        parking.update(true, 0, 0, 0.1, platform);
        assertEquals(0, parking.lateralCorrection());
    }

    @Test
    void sustainedSlipCannotAccumulateUnboundedRestoringForce() {
        TrackParking parking = new TrackParking();
        for (int step = 0; step < 10000; step++) parking.update(true, 0, 0.04, 0.05, null);
        assertEquals(7.2, parking.lateralCorrection(), 1e-9);
        parking.update(true, 0, 1, 0.05, null);
        assertEquals(0, parking.lateralCorrection());
    }
}
