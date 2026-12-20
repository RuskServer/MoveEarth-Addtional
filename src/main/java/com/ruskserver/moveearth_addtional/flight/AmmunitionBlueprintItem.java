package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class AmmunitionBlueprintItem extends Item {
    public AmmunitionBlueprintItem(Properties properties) { super(properties); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flags) {
        var design = AmmunitionDesign.fromBlueprint(stack);
        if (design == null) return;
        tooltip.add(AmmunitionDesign.text("blueprint_settings", AmmunitionDesign.text("kind." + design.kind().key),
                AmmunitionDesign.text("tracer." + design.tracer().key)).copy().withStyle(ChatFormatting.GRAY));
    }
}
