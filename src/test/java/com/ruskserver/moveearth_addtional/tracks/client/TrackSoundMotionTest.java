package com.ruskserver.moveearth_addtional.tracks.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrackSoundMotionTest {
    @Test
    void stationaryAndInvalidSpeedsAreSilent() {
        assertEquals(0, TrackSoundMotion.volume(0));
        assertEquals(0, TrackSoundMotion.volume(0.15F));
        assertEquals(0, TrackSoundMotion.volume(Float.NaN));
        assertEquals(0, TrackSoundMotion.volume(Float.POSITIVE_INFINITY));
    }

    @Test
    void reverseAndForwardShareBoundedSoundResponse() {
        assertEquals(TrackSoundMotion.volume(5), TrackSoundMotion.volume(-5));
        assertEquals(TrackSoundMotion.pitch(5), TrackSoundMotion.pitch(-5));
        assertTrue(TrackSoundMotion.volume(6) > TrackSoundMotion.volume(2));
        assertEquals(0.65F, TrackSoundMotion.volume(100));
        assertEquals(1.35F, TrackSoundMotion.pitch(100));
        assertEquals(0.75F, TrackSoundMotion.pitch(Float.NaN));
    }
}
