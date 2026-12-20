package com.ruskserver.moveearth_addtional.tracks.sync;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackUpdatePolicyTest {
    private static TrackUpdatePolicy.Snapshot snapshot() {
        return new TrackUpdatePolicy.Snapshot("ready", 1, 10, 0.1F, 1, 100, 50, 60, 1000, 100, 200);
    }

    @Test
    void parkedLoopsPrepareOncePerSecondButInputsReactImmediately() {
        for (long tick = 1; tick < 20; tick++)
            assertFalse(TrackUpdatePolicy.shouldPrepare(false, false, false, tick));
        assertTrue(TrackUpdatePolicy.shouldPrepare(false, false, false, 20));
        assertTrue(TrackUpdatePolicy.shouldPrepare(false, true, false, 1));
        assertTrue(TrackUpdatePolicy.shouldPrepare(false, false, true, 1));
        assertTrue(TrackUpdatePolicy.shouldPrepare(true, false, false, 1));
    }

    @Test
    void stoppedDriverGetsOneFinalPrepareToClearItsState() {
        assertTrue(TrackUpdatePolicy.shouldPrepare(false, false, true, 7));
        assertFalse(TrackUpdatePolicy.shouldPrepare(false, false, false, 7));
    }

    @Test
    void syncSlotsAreStaggeredAndHeartbeatIsSparse() {
        assertTrue(TrackUpdatePolicy.due(10, 0, 10));
        assertFalse(TrackUpdatePolicy.due(10, 1, 10));
        assertTrue(TrackUpdatePolicy.due(11, 1, 10));
        assertFalse(TrackUpdatePolicy.shouldSend(snapshot(), snapshot(), 100, 0),
                "the old 5 s resend of unchanged wheels is gone");
        assertTrue(TrackUpdatePolicy.shouldSend(snapshot(), snapshot(), TrackUpdatePolicy.HEARTBEAT_TICKS, 0));
        assertFalse(TrackUpdatePolicy.shouldSend(snapshot(), snapshot(), 90, 0));
    }

    private static TrackUpdatePolicy.Snapshot loop(float speed, float... compression) {
        return new TrackUpdatePolicy.Snapshot("ready", 1, speed, compression, 1, 100, 50, 60, 1000, 100, 200);
    }

    @Test
    void parkedLoopSendsNothingBetweenHeartbeats() {
        var parked = loop(0, 0, 0.1F, -0.05F, 0.2F, 0);
        int sent = 0;
        for (long tick = 1; tick < TrackUpdatePolicy.HEARTBEAT_TICKS; tick++)
            if (TrackUpdatePolicy.shouldSend(parked, loop(0, 0, 0.1F, -0.05F, 0.2F, 0), tick, 0)) sent++;
        assertEquals(0, sent);
    }

    @Test
    void packedLoopSendsWhenAnyMemberCompressionMoves() {
        var previous = loop(5, 0, 0.1F, 0.1F, 0.1F, 0);
        assertFalse(TrackUpdatePolicy.changed(previous, loop(5, 0, 0.1F, 0.105F, 0.1F, 0)),
                "jitter below the threshold on one member stays silent");
        assertTrue(TrackUpdatePolicy.changed(previous, loop(5, 0, 0.1F, 0.13F, 0.1F, 0)));
        assertTrue(TrackUpdatePolicy.shouldSend(previous, loop(5, 0, 0.1F, 0.13F, 0.1F, 0), 10, 0));
        assertTrue(TrackUpdatePolicy.changed(previous, loop(5, 0, 0.1F, 0.1F, 0)),
                "a different member count is a change");
    }

    @Test
    void movingLoopSendsOnePacketPerHalfSecondForAllWheels() {
        var last = loop(0, new float[18]);
        int sent = 0;
        for (int tick = 1; tick <= 40; tick++) {
            float[] compression = new float[18];
            for (int index = 0; index < compression.length; index++) compression[index] = tick * 0.02F + index * 0.001F;
            var next = loop(tick, compression);
            if (TrackUpdatePolicy.shouldSend(last, next, tick, 0)) {
                last = next;
                sent++;
            }
        }
        assertEquals(4, sent, "18 wheels move with one head packet at 2 Hz instead of 18 packets");
    }

    @Test
    void membersOnlyResendTheirOwnTopology() {
        assertTrue(TrackUpdatePolicy.memberNeedsSync(Long.MIN_VALUE, 0));
        assertFalse(TrackUpdatePolicy.memberNeedsSync(3, 3));
        assertTrue(TrackUpdatePolicy.memberNeedsSync(3, 4));
    }

    @Test
    void snapshotKeepsItsOwnCopyOfThePackedArray() {
        float[] compression = {0.1F, 0.2F};
        var snapshot = loop(1, compression);
        compression[0] = 0.3F;
        assertEquals(0.1F, snapshot.compression()[0]);
    }

    @Test
    void unchangedOrTinyJitterDoesNotSendAnotherPacket() {
        var previous = snapshot();
        assertFalse(TrackUpdatePolicy.changed(previous, previous));
        var jitter = new TrackUpdatePolicy.Snapshot("ready", 1, 10.005F, 0.101F, 1.0001F,
                100.1F, 50.1F, 60.1F, 1000, 100, 200);
        assertFalse(TrackUpdatePolicy.changed(previous, jitter));
    }

    @Test
    void visibleStateAndTopologyChangesAlwaysSynchronize() {
        var previous = snapshot();
        assertTrue(TrackUpdatePolicy.changed(null, previous));
        assertTrue(TrackUpdatePolicy.changed(previous,
                new TrackUpdatePolicy.Snapshot("overload", 1, 10, 0.1F, 1, 100, 50, 60, 1000, 100, 200)));
        assertTrue(TrackUpdatePolicy.changed(previous,
                new TrackUpdatePolicy.Snapshot("ready", 2, 10, 0.1F, 1, 100, 50, 60, 1000, 100, 200)));
        assertTrue(TrackUpdatePolicy.changed(previous,
                new TrackUpdatePolicy.Snapshot("ready", 1, 10, 0.12F, 1, 100, 50, 60, 1000, 100, 200)));
        assertTrue(TrackUpdatePolicy.changed(previous,
                new TrackUpdatePolicy.Snapshot("ready", 1, 10, 0.1F, 1, 100, 50, 60, 1100, 100, 200)));
        assertTrue(TrackUpdatePolicy.changed(previous,
                new TrackUpdatePolicy.Snapshot("ready", 1, 10, 0.1F, 1, 100, 50, 60, 1000, 120, 200)));
    }

    @Test
    void constantMovementCannotSendMoreThanTwicePerSecond() {
        var last = snapshot();
        int sent = 0;
        for (int tick = 1; tick <= 20; tick++) {
            var next = new TrackUpdatePolicy.Snapshot("ready", 1, 10 + tick, tick * 0.02F,
                    1, 100, 50 + tick, 60 + tick, 1000, 100, 200);
            if (TrackUpdatePolicy.shouldSend(last, next, tick, 0)) {
                last = next;
                sent++;
            }
        }
        assertEquals(2, sent);
        var urgent = new TrackUpdatePolicy.Snapshot("no_power", 1, 0, 0, 1, 0, 0, 0, 1000, 0, 0);
        assertTrue(TrackUpdatePolicy.shouldSend(last, urgent, 21, 0));
    }

    @Test
    void telemetryAloneSendsOncePerSecond() {
        var previous = snapshot();
        var current = new TrackUpdatePolicy.Snapshot("ready", 1, 10, 0.1F, 1, 100, 80, 90, 1000, 100, 200);
        assertFalse(TrackUpdatePolicy.shouldSend(previous, current, 10, 0));
        assertTrue(TrackUpdatePolicy.shouldSend(previous, current, 20, 0));
    }

    @Test
    void stressNoiseIsQuantizedAndChangesAreRateLimitedButStopIsImmediate() {
        assertEquals(10.25F, TrackUpdatePolicy.quantizeStress(10.001F));
        assertEquals(0, TrackUpdatePolicy.quantizeStress(Float.NaN));
        assertFalse(TrackUpdatePolicy.shouldUpdateStress(100, 100.25F, 10, 0));
        assertFalse(TrackUpdatePolicy.shouldUpdateStress(100, 110, 4, 0));
        assertTrue(TrackUpdatePolicy.shouldUpdateStress(100, 110, 5, 0));
        assertTrue(TrackUpdatePolicy.shouldUpdateStress(100, 0, 1, 0));
        assertTrue(TrackUpdatePolicy.shouldUpdateStress(0, 100, 1, 0));
        assertFalse(TrackUpdatePolicy.shouldUpdateStress(100, 99.75F, 5, 0));
        assertTrue(TrackUpdatePolicy.shouldUpdateStress(100, 99.75F, 5, 0, true),
                "a sub-tolerance decrease must allow an overloaded network to recover");
    }
}
