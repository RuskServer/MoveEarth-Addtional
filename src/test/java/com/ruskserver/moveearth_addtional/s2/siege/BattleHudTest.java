package com.ruskserver.moveearth_addtional.s2.siege;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BattleHudTest {
    @Test void roundTripForBothSidesAndNoFlags() {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (boolean attack : List.of(true, false)) {
                for (var goal : BattleHud.Goal.values()) {
                    var point = new BattleHud.Point(false, true, 30);
                    assertEquals(2f / 3, point.fraction());
                    var hud = new BattleHud(UUID.randomUUID(), ResourceLocation.withDefaultNamespace("overworld"),
                            attack, goal, 1, .5f, 1232, 888, goal == BattleHud.Goal.FLAGS
                            ? List.of(point, point, point, point) : List.of());
                    BattleHud.CODEC.encode(b, hud);
                    assertEquals(hud, BattleHud.CODEC.decode(b));
                    assertFalse(b.isReadable());
                }
            }
        } finally {
            b.release();
        }
    }
}
