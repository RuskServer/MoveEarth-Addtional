package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.industry.OrdnanceEntity;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class OrdnanceBlueprintItem extends Item {
    public OrdnanceBlueprintItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var blueprint = player.getItemInHand(hand);
        if (!player.isCreative() || level.dimension().equals(ShipyardService.DESIGN))
            return InteractionResultHolder.pass(blueprint);
        if (player instanceof ServerPlayer server) {
            var job = OrdnanceEntity.Job.read(blueprint, blueprint.is(ModItems.CANNON_BLUEPRINT.get()));
            if (job == null) {
                server.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                        "cannon.moveearth_addtional.blueprint_invalid")));
                return InteractionResultHolder.fail(blueprint);
            }
            var product = job.product();
            var inventory = server.getInventory();
            // Creative inventory.add can discard a remainder. Check the entire footprint first.
            if (!BulkInventory.roomForStack(inventory, product)) {
                server.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                        "cannon.moveearth_addtional.product_inventory_full")));
                return InteractionResultHolder.fail(blueprint);
            }
            inventory.add(product);
            server.inventoryMenu.broadcastChanges();
        }
        return InteractionResultHolder.sidedSuccess(blueprint, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flags) {
        var design = AmmunitionDesign.fromBlueprint(stack);
        if (design == null) return;
        tooltip.add(AmmunitionDesign.text("blueprint_settings", AmmunitionDesign.text("kind." + design.kind().key),
                AmmunitionDesign.text("tracer." + design.tracer().key)).copy().withStyle(ChatFormatting.GRAY));
    }
}
