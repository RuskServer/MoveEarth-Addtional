package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.api.ShipCapture;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipCaptureTest {
    @Test void emptyCaptureSurvivesNbtRoundTrip() {
        var origin = new BlockPos(1_000_008, 300, 8);
        var capture = new ShipCapture(Map.of(), Map.of(), origin);

        var tag = capture.save();
        assertEquals(1, tag.getInt("version"));

        // No blocks means no registry lookups, so a null provider is safe here.
        var loaded = ShipCapture.load(tag, null);
        assertEquals(origin, loaded.sourceOrigin());
        assertTrue(loaded.blocks().isEmpty());
        assertTrue(loaded.tiles().isEmpty());
    }

    @Test void loadRejectsUnknownVersion() {
        var tag = new CompoundTag();
        tag.putInt("version", 99);
        assertThrows(IllegalArgumentException.class, () -> ShipCapture.load(tag, null));
    }

    @Test void loadRejectsTruncatedOrigin() {
        var tag = new CompoundTag();
        tag.putInt("version", 1);
        tag.putIntArray("origin", new int[] {1, 2});
        assertThrows(IllegalArgumentException.class, () -> ShipCapture.load(tag, null));
    }

    @Test void tileTagIsDefensivelyCopied() {
        var tag = new CompoundTag();
        tag.putString("key", "before");
        var tile = new ShipCapture.Tile("minecraft:chest", tag);
        tag.putString("key", "after");
        assertEquals("before", tile.tag().getString("key"));
    }
}
