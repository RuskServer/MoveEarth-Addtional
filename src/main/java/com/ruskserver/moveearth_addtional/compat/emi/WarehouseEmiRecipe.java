package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.warehouse.WarehouseEncounterState;
import com.ruskserver.moveearth_addtional.warehouse.WarehouseRewardTable;
import com.ruskserver.moveearth_addtional.warehouse.WarehouseRewardTable.Drop;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;

import java.util.ArrayList;
import java.util.List;

import static com.ruskserver.moveearth_addtional.compat.emi.MoveEarthEmiPlugin.text;

final class WarehouseEmiRecipe extends BasicEmiRecipe {
    private final WarehouseGuardPortrait portrait = new WarehouseGuardPortrait();
    private final List<Drop> guaranteed = WarehouseRewardTable.guaranteedDrops().stream().filter(Drop::exists).toList();
    private final List<Drop> bonus = WarehouseRewardTable.bonusDrops().stream().filter(Drop::exists).toList();

    WarehouseEmiRecipe(EmiRecipeCategory category) {
        super(category, MoveEarthEmiPlugin.id("/warehouse/reward"), 162, 120);
        var drops = new ArrayList<EmiStack>();
        for (var drop : guaranteed) drops.add(EmiStack.of(drop.least()));
        float chance = 1.0F / WarehouseRewardTable.bonusDrops().size();
        for (var drop : bonus) drops.add(EmiStack.of(drop.least()).setChance(chance));
        outputs = List.copyOf(drops);
    }

    @Override public boolean supportsRecipeTree() { return !outputs.isEmpty(); }

    @Override public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, width, 45, (graphics, mouseX, mouseY, delta) -> portrait.draw(graphics, mouseX, mouseY));
        label(widgets, "warehouse_reward.boss", 46);
        label(widgets, "warehouse_reward.guaranteed", 58);
        place(widgets, guaranteed, 0, 69);
        label(widgets, "warehouse_reward.bonus", 88);
        place(widgets, bonus, guaranteed.size(), 99);
        var title = text("warehouse_reward.boss");
        RecipeHover.area(widgets, title, () -> RecipeHover.notes(title, List.of(text("warehouse_reward.cooldown",
                WarehouseEncounterState.COOLDOWN_TICKS / 20 / 60 / 60))), 0, 46, width, 11);
    }

    private void label(WidgetHolder widgets, String key, int y) {
        var label = text(key);
        int nameWidth = net.minecraft.client.Minecraft.getInstance().font.width(label);
        widgets.addText(label, (width - nameWidth) / 2, y, 0xFF434343, false);
    }

    private void place(WidgetHolder widgets, List<Drop> drops, int output, int y) {
        int x = (width - drops.size() * 20) / 2 + 1;
        for (var drop : drops) {
            var slot = widgets.addSlot(outputs.get(output++), x, y).recipeContext(this);
            if (drop.varies()) slot.appendTooltip(text("warehouse_reward.range", drop.min(), drop.max()));
            x += 20;
        }
    }
}
