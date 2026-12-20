package com.ruskserver.moveearth_addtional.s2.reinforcement;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BrushFaceTest {
    @Test void allFacesUseTheSamePlaneForPreviewApplyAndStrip() {
        for (var face : Direction.values()) {
            for (int radius = 0; radius <= 2; radius++) {
                var offsets = ReinforcementBrushPattern.onFace(face, radius);
                assertEquals((2 * radius + 1) * (2 * radius + 1), offsets.size());
                for (var offset : offsets) {
                    assertEquals(0, offset.x() * face.getStepX() + offset.y() * face.getStepY()
                            + offset.z() * face.getStepZ());
                }
            }
        }
    }
}
