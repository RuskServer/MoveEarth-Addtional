package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistantTracerTest {
    @Test void segmentIncludesFlybysButNotInfiniteExtensions() {
        var a = new Vec3(-180, 600, 0);
        var b = new Vec3(180, 600, 0);
        assertTrue(CannonEffectBroadcast.withinTraceRange(Vec3.ZERO, a, b));
        assertFalse(CannonEffectBroadcast.withinTraceRange(new Vec3(0, -1, 0), a, b));
        assertFalse(CannonEffectBroadcast.withinTraceRange(new Vec3(181, 0, 0), a, b));
        assertFalse(CannonEffectBroadcast.withinTraceRange(Vec3.ZERO, a, a));
        assertTrue(CannonEffectBroadcast.withinTraceRange(a, a, a));
    }
}
