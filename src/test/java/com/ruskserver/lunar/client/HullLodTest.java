package com.ruskserver.lunar.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HullLodTest {
    @Test
    void disabledLodAlwaysRendersFull() {
        assertEquals(HullLod.Tier.FULL, HullLod.tier(1_000_000, 96, 192, 300, false));
        assertEquals(HullLod.Tier.FULL, HullLod.tier(0, 96, 192, 300, false));
    }

    @Test
    void tiersFollowTheConfiguredRanges() {
        assertEquals(HullLod.Tier.FULL, HullLod.tier(95.9 * 95.9, 96, 192, 300, true));
        assertEquals(HullLod.Tier.FULL, HullLod.tier(96.0 * 96.0, 96, 192, 300, true));
        assertEquals(HullLod.Tier.REDUCED, HullLod.tier(96.1 * 96.1, 96, 192, 300, true));
        assertEquals(HullLod.Tier.REDUCED, HullLod.tier(192.0 * 192.0, 96, 192, 300, true));
        assertEquals(HullLod.Tier.PROXY, HullLod.tier(192.1 * 192.1, 96, 192, 300, true));
        assertEquals(HullLod.Tier.PROXY, HullLod.tier(300.0 * 300.0, 96, 192, 300, true));
        assertEquals(HullLod.Tier.CULLED, HullLod.tier(300.1 * 300.1, 96, 192, 300, true));
    }

    @Test
    void customRangesAreRespected() {
        assertEquals(HullLod.Tier.REDUCED, HullLod.tier(9 * 9, 8, 32, 64, true));
        assertEquals(HullLod.Tier.PROXY, HullLod.tier(50 * 50, 8, 32, 64, true));
        assertEquals(HullLod.Tier.CULLED, HullLod.tier(65 * 65, 8, 32, 64, true));
    }
}
