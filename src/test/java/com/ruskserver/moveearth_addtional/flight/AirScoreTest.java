package com.ruskserver.moveearth_addtional.flight;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AirScoreTest {
    @Test void scoreRoundTripIncludesCountdownAndSpectatorState() {
        for (var phase : AirScore.Phase.values()) {
            var score = new AirScore(phase, 195, 3600, 4, 0, true, true, 5);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                AirScore.CODEC.encode(buffer, score);
                assertEquals(score, AirScore.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally {
                buffer.release();
            }
        }
    }
}
