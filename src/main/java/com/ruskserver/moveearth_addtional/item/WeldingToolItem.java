package com.ruskserver.moveearth_addtional.item;

import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public final class WeldingToolItem extends Item {
    public WeldingToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            return ReinforcementService.strip(player, context.getClickedPos(), context.getClickedFace());
        }
        return ReinforcementService.apply(player, context.getClickedPos(), context.getClickedFace());
    }
}
