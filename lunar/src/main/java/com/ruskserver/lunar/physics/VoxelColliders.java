package com.ruskserver.lunar.physics;

import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public final class VoxelColliders {
    private VoxelColliders() {}

    public static List<LunarPhysics.Collider> boxes(VoxelShape shape) {
        return shape.toAabbs().stream().map(box -> LunarPhysics.Collider.fromBounds(
            new LunarPhysics.Vec(box.minX, box.minY, box.minZ),
            new LunarPhysics.Vec(box.maxX, box.maxY, box.maxZ))).toList();
    }
}
