package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.industry.SteamAge;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import dev.emi.emi.api.render.EmiTooltipComponents;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.serializer.EmiStackSerializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Steam is stored as a number by the machines. Give it a recipe-tree identity without adding a fluid or item. */
final class SteamEmiStack extends EmiStack {
    private static final ResourceLocation ID = MoveEarthEmiPlugin.id("steam");

    static final EmiStackSerializer<SteamEmiStack> SERIALIZER = new EmiStackSerializer<>() {
        @Override public String getType() { return "moveearth_steam"; }

        @Override public EmiStack create(ResourceLocation id, DataComponentPatch changes, long amount) {
            return ID.equals(id) && amount > 0 ? new SteamEmiStack(amount) : EmiStack.EMPTY;
        }
    };

    SteamEmiStack(long amount) {
        this.amount = amount;
    }

    @Override public EmiStack copy() {
        var stack = new SteamEmiStack(amount);
        stack.chance = chance;
        stack.comparison = comparison;
        return stack.setRemainder(getRemainder().copy());
    }

    @Override public boolean isEmpty() { return false; }
    @Override public DataComponentPatch getComponentChanges() { return DataComponentPatch.EMPTY; }
    @Override public Object getKey() { return ID; }
    @Override public ResourceLocation getId() { return ID; }
    @Override public Component getName() { return MoveEarthEmiPlugin.text("steam"); }
    @Override public List<Component> getTooltipText() { return List.of(getName()); }

    @Override public List<ClientTooltipComponent> getTooltip() {
        var tooltip = new ArrayList<ClientTooltipComponent>();
        tooltip.add(EmiTooltipComponents.of(getName()));
        if (amount > 1) tooltip.add(MachineTooltip.of(getName()).row(MoveEarthEmiPlugin.text("total_steam"),
                Component.literal(MoveEarthEmiPlugin.decimal(amount)), MachineTooltip.SUPPLY));
        tooltip.addAll(super.getTooltip());
        return tooltip;
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float delta, int flags) {
        if ((flags & RENDER_ICON) != 0) {
            graphics.renderItem(SteamAge.PIPE.get().asItem().getDefaultInstance(), x, y);
        }
        if ((flags & RENDER_AMOUNT) != 0 && amount > 1) {
            var font = Minecraft.getInstance().font;
            String label = Long.toString(amount);
            graphics.drawString(font, label, x + 16 - font.width(label), y + 8, 0xFFFFFFFF);
        }
    }
}
