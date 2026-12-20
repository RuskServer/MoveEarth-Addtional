package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.industry.CokeOvenMenu;
import com.ruskserver.moveearth_addtional.industry.SteamAge;
import com.ruskserver.moveearth_addtional.industry.SteamMachineEntity;
import com.ruskserver.moveearth_addtional.industry.SteamMachineMenu;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.ruskserver.moveearth_addtional.client.ui.IndustryGui.*;

/** Renders the working area of the machine with interactive EMI recipe slots. */
final class IndustryEmiRecipe extends BasicEmiRecipe {
    private static final int GAUGE_STACK_X = 25, GAUGE_STACK_Y = 67;
    private final SteamAge.Kind machine;
    private final List<Component> notes;
    private final int duration;
    private final int waterAmount;

    static IndustryEmiRecipe batchOven(EmiRecipeCategory category, String path, List<EmiIngredient> inputs,
                                     List<EmiIngredient> parts, EmiStack result, List<Component> notes, int ticks) {
        return new IndustryEmiRecipe(category, path, null, inputs, parts, result, notes, ticks, 0);
    }

    IndustryEmiRecipe withBonus(EmiStack bonus) {
        outputs=List.of(outputs.getFirst(),bonus);
        return this;
    }
    static IndustryEmiRecipe steam(EmiRecipeCategory category, String path, SteamAge.Kind machine,
                                   List<EmiIngredient> inputs, EmiStack station, EmiStack result,
                                   List<Component> notes, int ticks, int waterAmount) {
        return new IndustryEmiRecipe(category, path, machine, inputs, List.of(station), result, notes, ticks, waterAmount);
    }

    private IndustryEmiRecipe(EmiRecipeCategory category, String path, SteamAge.Kind machine,
                              List<EmiIngredient> ingredients, List<EmiIngredient> equipment, EmiStack result,
                              List<Component> notes, int ticks, int waterAmount) {
        super(category, MoveEarthEmiPlugin.id("/" + path),
                machine == null ? COKE_WIDTH : STEAM_WIDTH, machine == null ? COKE_PANEL_HEIGHT : STEAM_PANEL_HEIGHT);
        this.machine = machine;
        this.inputs = List.copyOf(ingredients);
        this.catalysts = List.copyOf(equipment);
        this.outputs = List.of(result);
        this.notes = List.copyOf(notes);
        this.duration = ticks;
        this.waterAmount = waterAmount;
    }

    @Override public void addWidgets(WidgetHolder widgets) {
        boolean boiler = machine == SteamAge.Kind.BOILER;
        long steam = boiler ? outputs.getFirst().getAmount() : inputs.stream()
                .filter(SteamEmiStack.class::isInstance).mapToLong(EmiIngredient::getAmount).sum();
        var batch = new RecipeHover.Batch(duration, steam, boiler, waterAmount, 1);
        var title = getCategory().getName();
        if (machine == null) {
            widgets.addDrawable(0, 0, width, height, (graphics, x, y, delta) -> drawOven(graphics));
            int y = CokeOvenMenu.SLOT_Y;
            cell(widgets, inputs.get(0), CokeOvenMenu.COAL_X, y);
            cell(widgets, inputs.get(1), CokeOvenMenu.CHARCOAL_X, y);
            cell(widgets, outputs.getFirst(), CokeOvenMenu.OUTPUT_X, y).recipeContext(this);
            for (int i = 0; i < catalysts.size(); i++) {
                widgets.addSlot(catalysts.get(i), 113 + i * 19, 6)
                        .drawBack(false).catalyst(true).appendTooltip(() -> RecipeHover.append(batch.body(), notes));
            }
            RecipeHover.area(widgets, title, batch::body, COKE_ARROW_X, y, ARROW_WIDTH, ARROW_HEIGHT);
            return;
        }

        widgets.addDrawable(0, 0, width, height, (graphics, x, y, delta) -> drawSteamMachine(graphics));
        int y = SteamMachineMenu.SLOT_Y;
        cell(widgets, inputs.getFirst(), SteamMachineMenu.PRIMARY_X, y);
        if (machine == SteamAge.Kind.BOILER) {
            waterCell(widgets, inputs.get(1), SteamMachineMenu.SECONDARY_X, y);
            widgets.addSlot(outputs.getFirst(), GAUGE_STACK_X, GAUGE_STACK_Y)
                    .drawBack(false).recipeContext(this);
            RecipeHover.area(widgets, title, batch::body, SteamMachineMenu.PRIMARY_X, y - 15, 19, 13);
        } else {
            if (machine.twoMaterials()) {
                cell(widgets, inputs.get(1), SteamMachineMenu.SECONDARY_X, y);
            } else if (machine == SteamAge.Kind.WASHER) {
                waterCell(widgets, inputs.getLast(), SteamMachineMenu.SECONDARY_X, y);
            }
            int steamIndex = machine.twoMaterials() ? 2 : 1;
            widgets.addSlot(inputs.get(steamIndex), GAUGE_STACK_X, GAUGE_STACK_Y)
                    .drawBack(false);
            if(outputs.size()>1)cell(widgets,outputs.get(1),SteamMachineMenu.OUTPUT_X,y-20).recipeContext(this);
            cell(widgets, outputs.getFirst(), SteamMachineMenu.OUTPUT_X, y).recipeContext(this);
            RecipeHover.area(widgets, title, batch::body, STEAM_ARROW_X, y, ARROW_WIDTH, ARROW_HEIGHT);
        }
        if (waterAmount > 0) {
            cell(widgets, EmiStack.of(Items.BUCKET), SteamMachineMenu.EMPTY_BUCKET_X, y).catalyst(true).appendTooltip(() -> RecipeHover.water(waterAmount));
            RecipeHover.area(widgets, title, () -> RecipeHover.water(waterAmount),
                    WATER_X - 1, WATER_Y - 1, WATER_WIDTH + 2, WATER_HEIGHT + 2);
        }
        var station = widgets.addSlot(catalysts.getFirst(), 166, 7).drawBack(false).catalyst(true);
        station.appendTooltip(() -> RecipeHover.append(batch.body(), notes));
    }

    private void drawOven(GuiGraphics graphics) {
        cokePanel(graphics, 0, 0, height);
        int y = CokeOvenMenu.SLOT_Y - 1;
        slot(graphics, CokeOvenMenu.COAL_X - 1, y);
        slot(graphics, CokeOvenMenu.CHARCOAL_X - 1, y);
        slot(graphics, CokeOvenMenu.OUTPUT_X - 1, y);
        flame(graphics, CokeOvenMenu.COAL_X + 1, CokeOvenMenu.SLOT_Y - 18, 14, true);
        progress(graphics, COKE_ARROW_X, CokeOvenMenu.SLOT_Y, animatedTick(), duration, true);
    }

    private void drawSteamMachine(GuiGraphics graphics) {
        steamPanel(graphics, 0, 0, height);
        int y = SteamMachineMenu.SLOT_Y - 1;
        slot(graphics, SteamMachineMenu.PRIMARY_X - 1, y);
        if (machine == SteamAge.Kind.BOILER || machine == SteamAge.Kind.WASHER || machine.twoMaterials()) {
            slot(graphics, SteamMachineMenu.SECONDARY_X - 1, y);
        }
        pressureGauge(graphics, GAUGE_X, GAUGE_Y, 0.64F);
        if (machine == SteamAge.Kind.BOILER) {
            flame(graphics, SteamMachineMenu.PRIMARY_X + 3, SteamMachineMenu.SLOT_Y - 14, 10, true);
        } else {
            slot(graphics, SteamMachineMenu.OUTPUT_X - 1, y);
            if(outputs.size()>1)slot(graphics,SteamMachineMenu.OUTPUT_X-1,y-20);
            progress(graphics, STEAM_ARROW_X, STEAM_ARROW_Y, animatedTick(), duration, false);
        }
        if (waterAmount > 0) {
            slot(graphics, SteamMachineMenu.EMPTY_BUCKET_X - 1, y);
            water(graphics, WATER_X, WATER_Y, waterAmount, SteamMachineEntity.WATER_CAPACITY);
        }
    }

    private int animatedTick() {
        return (int) Math.min(duration, System.currentTimeMillis() / 50L % (duration + 10L));
    }

    private void waterCell(WidgetHolder widgets, EmiIngredient water, int x, int y) {
        // The machine takes a bucket in this slot, while the recipe consumes measured water.
        widgets.add(new SlotWidget(water, x - 1, y - 1) {
            @Override public void drawStack(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
                graphics.renderItem(Items.WATER_BUCKET.getDefaultInstance(), x, y);
            }
        }).drawBack(false).appendTooltip(() -> RecipeHover.water(waterAmount));
    }

    private static SlotWidget cell(WidgetHolder widgets, EmiIngredient ingredient, int x, int y) {
        return widgets.addSlot(ingredient, x - 1, y - 1).drawBack(false);
    }
}
