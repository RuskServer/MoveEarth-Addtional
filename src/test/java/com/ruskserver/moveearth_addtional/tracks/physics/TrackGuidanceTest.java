package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackGuidanceTest {
    private static final TrackGuidance.Vector FORWARD = new TrackGuidance.Vector(0, 0, 1);
    private static final TrackGuidance.Vector UP = new TrackGuidance.Vector(0, 1, 0);

    @Test
    void crossSlopeCannotSteerSupportOrDriveForce() {
        var frame = TrackGuidance.frame(FORWARD, UP, new TrackGuidance.Vector(0.35, 0.85, -0.2));
        assertEquals(0, frame.support().x(), 1e-9);
        assertEquals(0, frame.forward().x(), 1e-9);
        assertEquals(1, frame.lateral().x(), 1e-9);
        assertEquals(0, frame.lateral().y(), 1e-9);
        assertEquals(0, frame.lateral().z(), 1e-9);
    }

    @Test
    void longitudinalSlopeStillTiltsDriveForceUpward() {
        var frame = TrackGuidance.frame(FORWARD, UP, new TrackGuidance.Vector(0, 0.8, -0.6));
        assertEquals(0, frame.forward().x(), 1e-9);
        assertTrue(frame.forward().y() > 0);
        assertTrue(frame.forward().z() > 0);
        assertEquals(0, frame.support().x(), 1e-9);
        assertEquals(0, frame.forward().dot(frame.support()), 1e-9);
    }

    @Test
    void flatGroundKeepsOrthogonalVehicleDirections() {
        var frame = TrackGuidance.frame(FORWARD, UP, UP);
        assertEquals(UP, frame.support());
        assertEquals(FORWARD, frame.forward());
        assertEquals(new TrackGuidance.Vector(1, 0, 0), frame.lateral());
    }

    @Test
    void sideFaceFallsBackToWorldUpInsteadOfPushingVehicleSideways() {
        var frame = TrackGuidance.frame(FORWARD, UP, new TrackGuidance.Vector(1, 0, 0));
        assertEquals(UP, frame.support());
        assertEquals(FORWARD, frame.forward());
    }
}
