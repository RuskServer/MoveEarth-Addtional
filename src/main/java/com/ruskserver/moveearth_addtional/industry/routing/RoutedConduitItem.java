package com.ruskserver.moveearth_addtional.industry.routing;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/** Use for blocks that can also be laid in a route. Sneak-use stays ordinary BlockItem placement. */
public final class RoutedConduitItem extends BlockItem {
    private final RoutableConduit conduit;

    public <T extends Block & RoutableConduit> RoutedConduitItem(T block, Properties properties) {
        super(block, properties);
        conduit = block;
    }

    RoutableConduit conduit() {
        return conduit;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context instanceof ConduitRouting.RoutePlacement route) return route.place();
        if (context.getPlayer() instanceof ServerPlayer player) ConduitRouting.clear(player);
        return super.useOn(context);
    }
}
