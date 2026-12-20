package com.ruskserver.moveearth_addtional.industry.routing;

import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Block rules used by both right-click placement and the route preview. */
public interface RoutableConduit {
    BlockState stateForNeighbors(Function<Direction, BlockState> neighbors);

    default boolean acceptsEndpoint(BlockState clicked, Direction face) {
        return true;
    }

    /**
     * Include the placed state's visual connections in the confirmation checksum.
     * The registry-synchronized block-state ID is sufficient for new conduit types.
     */
    default int appendRouteSignature(int seed, BlockState placedState) {
        return 31 * seed + Block.getId(placedState);
    }
}
