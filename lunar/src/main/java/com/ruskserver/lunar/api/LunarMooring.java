package com.ruskserver.lunar.api;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Called after edits, before forces. Return null for free motion. Never mutate the hull from here. */
@FunctionalInterface
public interface LunarMooring {
    ShipTransform anchor(ServerLevel level, UUID id, BlockPos origin, Map<BlockPos,BlockState> blocks,
                         ShipTransform pose);
}
