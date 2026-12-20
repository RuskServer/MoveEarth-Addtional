package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.lunar.api.ShipTransform;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleRenderFrameTest {
    @Test void shipTranslationMovesPointsButNotDirections() {
        var pose = new ShipTransform(new Vec3(100, 50, -30), 0, 1, 0, 1);
        var anchor = new BlockPos(20000000, 64, 20000000);
        var frame = new LunarClient.RenderFrame(anchor, pose);
        Vec3 point = VehicleRenderFrame.center(frame, anchor.east(), new Vec3(.5, 0, 0));
        assertEquals(0, point.distanceTo(new Vec3(100.5, 50.5, -32)), 1e-9);
        Vec3 axis = VehicleRenderFrame.direction(pose, new Vec3(2, 0, 0));
        assertEquals(0, axis.distanceTo(new Vec3(0, 0, -2)), 1e-9);
    }

    @Test void missingAndReplacedHullsCannotReceiveAttachments() {
        var hull = new LunarClient.RenderedHull(3, ShipTransform.at(Vec3.ZERO), Map.of());
        assertFalse(VehicleRenderFrame.matches(null, 3));
        assertFalse(VehicleRenderFrame.matches(hull, 2));
        assertTrue(VehicleRenderFrame.matches(hull, 3));
        assertNull(VehicleRenderFrame.attachedHull(null, 3, 42));
    }
}
