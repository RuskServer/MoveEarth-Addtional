package com.ruskserver.moveearth_addtional.tracks.physics;

import com.ruskserver.moveearth_addtional.tracks.TrackSize;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackMathTest {
    @Test
    void startingTractionUsesCurrentSpeedInsteadOfCruiseSpeed() {
        assertEquals(12000, TrackMath.forceAtSpeed(3000, 0, 0.55, 120000), 1e-9);
        assertEquals(300, TrackMath.forceAtSpeed(3000, 10, 0.55, 120000), 1e-9);
        assertEquals(0, TrackMath.forceAtSpeed(0, 0, 0.55, 120000), 1e-9);
        assertEquals(100, TrackMath.forceAtSpeed(3000, 0, 1, 100), 1e-9);
    }

    @Test
    void massAndAvailableForceIntegrateIntoMetersPerSecond() {
        double light = TrackMath.acceleratedSpeed(0, 20, 1000, 1000, 3, 0.05);
        double heavy = TrackMath.acceleratedSpeed(0, 20, 2000, 1000, 3, 0.05);
        assertEquals(0.05, light, 1e-9);
        assertEquals(light / 2, heavy, 1e-9);
        assertEquals(0, TrackMath.acceleratedSpeed(0, 20, 1000, 0, 3, 0.05));
        assertEquals(-light, TrackMath.acceleratedSpeed(0, -20, 1000, 1000, 3, 0.05), 1e-9);
        assertEquals(20, TrackMath.acceleratedSpeed(19, 20, 1000, 10000, 3, 1), 1e-9);
    }

    @Test
    void tractionCapStopsCompressionSpikesWithoutRemovingNormalGrip() {
        assertEquals(20000, TrackMath.tractionLimit(100000, 3, 1000, 10, 2), 1e-9);
        assertEquals(3000, TrackMath.tractionLimit(1000, 3, 1000, 10, 2), 1e-9);
        assertEquals(0, TrackMath.tractionLimit(Double.NaN, 3, 1000, 10, 2));
    }

    @Test
    void cruiseSpeedBoostDoesNotCreateExtraPower() {
        double baseScale = 0.35;
        double boostedScale = baseScale * 4;
        double baseSpeed = TrackMath.speed(32, TrackSize.MEDIUM.radius(true), baseScale);
        double boostedSpeed = TrackMath.speed(32, TrackSize.MEDIUM.radius(true), boostedScale);
        assertEquals(baseSpeed * 4, boostedSpeed, 1e-9);
        double force = TrackMath.forceLimit(100, 32, TrackSize.MEDIUM, 30, 1e9, boostedScale);
        assertEquals(3000, force * boostedSpeed, 1e-9);
    }

    @Test
    void largeTrackCruiseIsSuitableForLongDistanceTravel() {
        double speed = TrackMath.speed(128, TrackSize.LARGE.radius(true), 0.35 * 4);
        assertTrue(speed > 15);
        assertTrue(500 / speed < 35);
    }

    @Test
    void sizeChangesSpeedAtSameRpm() {
        double medium = TrackMath.speed(32, TrackSize.MEDIUM.radius(true), 0.35);
        assertEquals(medium * 0.75, TrackMath.speed(32, TrackSize.SMALL.radius(true), 0.35), 1e-9);
        assertEquals(medium * 1.5, TrackMath.speed(32, TrackSize.LARGE.radius(true), 0.35), 1e-9);
        assertEquals(-medium, TrackMath.speed(-32, TrackSize.MEDIUM.radius(true), 0.35), 1e-9);
    }

    @Test
    void smallerWheelPullsHarderOnSamePowerAndRpm() {
        double small = TrackMath.forceLimit(100, 32, TrackSize.SMALL, 30, 120000, 0.35);
        double medium = TrackMath.forceLimit(100, 32, TrackSize.MEDIUM, 30, 120000, 0.35);
        double large = TrackMath.forceLimit(100, 32, TrackSize.LARGE, 30, 120000, 0.35);
        assertTrue(small > medium);
        assertTrue(medium > large);
        assertEquals(2, small / large, 1e-9);
    }

    @Test
    void gearingToSameSpeedPreservesForceBudget() {
        double small = TrackMath.forceLimit(100, 64, TrackSize.SMALL, 30, 120000, 0.35);
        double large = TrackMath.forceLimit(100, 32, TrackSize.LARGE, 30, 120000, 0.35);
        assertEquals(small, large, 1e-9);
    }

    @Test
    void enoughPowerReachesSizeSpecificStructuralCaps() {
        double small = TrackMath.forceLimit(1e9, 32, TrackSize.SMALL, 30, 120000, 0.35);
        double medium = TrackMath.forceLimit(1e9, 32, TrackSize.MEDIUM, 30, 120000, 0.35);
        double large = TrackMath.forceLimit(1e9, 32, TrackSize.LARGE, 30, 120000, 0.35);
        assertEquals(0.65 / 0.75, small / medium, 1e-9);
        assertEquals(1.5, large / medium, 1e-9);
    }

    @Test
    void zeroRpmAndZeroCapacityCannotDrive() {
        assertEquals(0, TrackMath.forceLimit(1000, 0, TrackSize.MEDIUM, 30, 120000, 0.35));
        assertEquals(0, TrackMath.forceLimit(0, 32, TrackSize.MEDIUM, 30, 120000, 0.35));
    }

    @Test
    void previousTrackLoadDoesNotOscillateAvailablePower() {
        double before = TrackMath.available(65536, 16384, 0, 4096, 0);
        double after = TrackMath.available(65536, 16384 + 20000, 20000, 4096, 0);
        assertEquals(45056, before);
        assertEquals(before, after);
    }

    @Test
    void externalLoadImmediatelyReducesBudgetAndCannotGoNegative() {
        double before = TrackMath.available(65536, 16000, 4000, 1000, 0.05);
        double after = TrackMath.available(65536, 26000, 4000, 1000, 0.05);
        assertEquals(10000, before - after, 1e-9);
        assertEquals(0, TrackMath.available(100, 110, 0, 10, 0.05));
    }

    @Test
    void preloadSupportsWeightWithoutSteadyCompression() {
        assertEquals(9810, TrackMath.support(1000, 9.81, 0, 0, 12, 1e6), 1e-9);
        assertTrue(TrackMath.support(1000, 9.81, 0, -1, 12, 1e6) > 9810);
        assertEquals(0, TrackMath.support(1000, 9.81, -1, 10, 12, 1e6));
        assertEquals(100, TrackMath.support(1000, 9.81, 1, -100, 12, 100));
    }
}
