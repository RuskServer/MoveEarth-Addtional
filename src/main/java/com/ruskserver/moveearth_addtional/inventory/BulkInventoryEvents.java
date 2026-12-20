package com.ruskserver.moveearth_addtional.inventory;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class BulkInventoryEvents {
    private BulkInventoryEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void validateHandSwap(LivingSwapItemsEvent.Hands event) {
        if (!(event.getEntity() instanceof Player player)) return;
        var inventory = player.getInventory();
        if (!BulkInventory.canPlace(inventory, Inventory.SLOT_OFFHAND, event.getItemSwappedToOffHand())
                || !BulkInventory.canPlace(inventory, inventory.selected, event.getItemSwappedToMainHand())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void showFootprint(ItemTooltipEvent event) {
        var size = BulkInventory.size(event.getItemStack());
        if (size != BulkInventory.SINGLE)
            event.getToolTip().add(Component.translatable(size.height() == 2
                            ? "tooltip.moveearth_addtional.bulk_vertical" : "tooltip.moveearth_addtional.bulk_size",
                    size.width(), size.height()).withStyle(ChatFormatting.GRAY));
    }
}
