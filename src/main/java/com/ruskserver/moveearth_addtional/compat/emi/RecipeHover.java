package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

import static com.ruskserver.moveearth_addtional.compat.emi.MoveEarthEmiPlugin.*;

final class RecipeHover {
    private RecipeHover() {}

    // EMI renders the title separately, just like vanilla renders the item name above a slot tooltip.
    static void area(WidgetHolder widgets, Component title, Supplier<MachineTooltip> body,
                     int x, int y, int width, int height) {
        widgets.addTooltip((mx, my) -> List.of(ClientTooltipComponent.create(title.getVisualOrderText()), body.get()),
                x, y, width, height);
    }

    static MachineTooltip notes(Component title, List<Component> lines) {
        return append(MachineTooltip.of(title), lines);
    }

    static MachineTooltip append(MachineTooltip tip, List<Component> lines) {
        for (var line : lines) tip.note(line, MoveEarthUi.MUTED);
        return tip;
    }

    static MachineTooltip water(int amount) {
        return MachineTooltip.of(text("water")).row(text("water"), Component.literal(decimal(amount) + " mB"),
                MachineTooltip.SUPPLY).note(text("water_refill"), MoveEarthUi.MUTED);
    }

    record Batch(int ticks, long steam, boolean generates, int water, float chance) {
        MachineTooltip body() {
            var tip = MachineTooltip.of(text("duration"))
                    .row(text("duration"), text("seconds", decimal(ticks / 20.0)), MachineTooltip.COST);
            if (steam > 0 && ticks > 0) {
                int color = generates ? MachineTooltip.GOOD : MachineTooltip.SUPPLY;
                tip.row(text(generates ? "generated" : "consumed"),
                        Component.literal(decimal((double) steam / ticks) + " /t"), color);
                tip.row(text("total_steam"), Component.literal(decimal(steam)), color);
            }
            if (water > 0) tip.row(text("water"), Component.literal(decimal(water) + " mB"), MachineTooltip.SUPPLY);
            if (chance < 1) {
                tip.row(text("success"), Component.literal(decimal(chance * 100) + "%"), MachineTooltip.GOOD);
                tip.row(text("failure"), Component.literal(decimal((1 - chance) * 100) + "%"), MachineTooltip.ALERT);
            }
            return tip;
        }
    }
}
