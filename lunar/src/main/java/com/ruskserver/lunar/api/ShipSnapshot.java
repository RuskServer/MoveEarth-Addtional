package com.ruskserver.lunar.api;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The server's committed view of a ship. Linear velocity is in blocks per second
 * at the center of mass, and angular velocity is in radians per second.
 */
public record ShipSnapshot(UUID id, ShipTransform transform, AABB worldBounds,
                           Vec3 velocity, Vec3 angularVelocity, Map<BlockPos, BlockState> blocks) {
    public ShipSnapshot {
        blocks = Map.copyOf(blocks);
    }
}
