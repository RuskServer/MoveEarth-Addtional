package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class WoodHarvestEvents {
    private WoodHarvestEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void requireAxe(BlockDropsEvent event) {
        if (event.getBreaker() instanceof Player player && !player.isCreative()
                && event.getState().is(BlockTags.LOGS) && !event.getTool().canPerformAction(ItemAbilities.AXE_DIG)) {
            event.getDrops().clear();
        }
    }
}
