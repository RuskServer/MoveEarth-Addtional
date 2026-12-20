package com.ruskserver.moveearth_addtional.s2.technology;

import static com.ruskserver.moveearth_addtional.s2.technology.ProgressCelebrations.*;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class ProgressCelebrationsTest {
    private static Notice notice(Kind kind) {
        return new Notice(kind, Component.literal(kind.name()), Component.empty());
    }

    @Test void ageWinsInEitherOrderWithoutExtendingWindow() {
        var age = notice(Kind.STEAM);
        var sp = notice(Kind.SP);
        assertEquals(new Pending(25,age),merge(merge(null,sp,20),age,24));
        assertEquals(new Pending(25,age),merge(merge(null,age,20),sp,24));
    }

    @Test void ordinaryProgressAndCompactModeNeverLaunch() {
        for (var kind : Kind.values()) assertEquals(0,rocketCount(kind,true));
        assertEquals(0,rocketCount(Kind.TECH,false));
        assertEquals(0,rocketCount(Kind.LEVEL,false));
        assertEquals(0,rocketCount(Kind.MAJOR,false));
    }

    @Test void milestonesUseBoundedSalvos() {
        assertEquals(1,rocketCount(Kind.SP,false));
        assertEquals(2,rocketCount(Kind.MAX,false));
        assertEquals(3,rocketCount(Kind.STEAM,false));
        assertEquals(3,rocketCount(Kind.ELECTRIC,false));
    }

    @Test void busyPlayersNeverGetABanner() {
        for (var kind : Kind.values()) assertFalse(banner(kind,true,1000));
    }

    @Test void ordinaryProgressWaitsForTheBannerGap() {
        assertFalse(banner(Kind.LEVEL,false,0));
        assertFalse(banner(Kind.LEVEL,false,BANNER_GAP - 1));
        assertTrue(banner(Kind.LEVEL,false,BANNER_GAP));
        assertFalse(banner(Kind.TECH,false,BANNER_GAP - 1));
        assertTrue(banner(Kind.TECH,false,BANNER_GAP));
    }

    @Test void milestonesAlwaysTakeTheBanner() {
        for (var kind : new Kind[] {Kind.SP, Kind.MAX, Kind.MAJOR, Kind.STEAM, Kind.ELECTRIC})
            assertTrue(banner(kind,false,0));
    }
}
