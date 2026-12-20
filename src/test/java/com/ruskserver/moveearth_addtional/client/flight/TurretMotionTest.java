package com.ruskserver.moveearth_addtional.client.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TurretMotionTest {
    @Test void crossesTheAngleSeamWithoutTurningThroughZero() {
        var motion = new TurretDisplayRenderer.Motion();
        motion.sample(0, 179, 0);
        motion.sample(1, -179, 30);
        assertTrue(motion.yaw > 179 && motion.yaw < 180);
        assertTrue(motion.pitch > 0 && motion.pitch < 30);
    }

    @Test void frameRateAndExtraRenderPassesDoNotChangeMotion() {
        var fast = new TurretDisplayRenderer.Motion();
        var slow = new TurretDisplayRenderer.Motion();
        fast.sample(0, 0, 0);
        slow.sample(0, 0, 0);
        for (int i = 1; i <= 32; i++) fast.sample(i / 8., 75, -20);
        slow.sample(4, 75, -20);
        slow.sample(4, 75, -20);
        assertEquals(fast.yaw, slow.yaw, .001f);
        assertEquals(fast.pitch, slow.pitch, .001f);
        fast.sample(50, 11, 25);
        assertEquals(11, fast.yaw);
        assertEquals(25, fast.pitch);
    }
}
