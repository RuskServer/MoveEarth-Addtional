package com.ruskserver.moveearth_addtional.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** A processing or gathering step whose displayed slots are also used by the tree. */
final class ProcessEmiRecipe extends BasicEmiRecipe {
    private static final int WIDTH = 162;
    private static final int LINE_HEIGHT = 11;
    private static final int NOTE_Y = 35;
    private static final int INSET = 6;
    private static final int TEXT = 0xFF404A54;
    private final List<Component> notes;
    private final boolean refinerPortrait;
    private final RecipeHover.Batch batch;

    ProcessEmiRecipe(EmiRecipeCategory category, String path, List<EmiIngredient> ingredients,
                     List<EmiIngredient> equipment, List<EmiStack> results, List<Component> notes,
                     boolean refinerPortrait) {
        this(category, path, ingredients, equipment, results, notes, refinerPortrait, null);
    }

    ProcessEmiRecipe(EmiRecipeCategory category, String path, List<EmiIngredient> ingredients,
                     List<EmiIngredient> equipment, List<EmiStack> results, List<Component> notes,
                     boolean refinerPortrait, RecipeHover.Batch batch) {
        super(category, MoveEarthEmiPlugin.id("/" + path),
                layoutWidth(ingredients, equipment, results), noteHeight(notes, layoutWidth(ingredients, equipment, results)) + (batch == null ? 0 : LINE_HEIGHT));
        this.batch = batch;
        inputs = List.copyOf(ingredients);
        catalysts = List.copyOf(equipment);
        outputs = List.copyOf(results);
        this.notes = List.copyOf(notes);
        this.refinerPortrait = refinerPortrait;
    }

    @Override public boolean supportsRecipeTree() {
        // A gathering step can have a valid output without consuming an ingredient.
        return !outputs.isEmpty();
    }

    @Override public void addWidgets(WidgetHolder widgets) {
        for (int i = 0; i < inputs.size(); i++) widgets.addSlot(inputs.get(i), i * 19, 7);
        int shift = equipmentShift(inputs, catalysts);
        for (int i = 0; i < catalysts.size(); i++) {
            int x = 83 + shift - (catalysts.size() - 1 - i) * 19;
            if (refinerPortrait) {
                widgets.addDrawable(63, 0, 39, 34,
                        (graphics, mouseX, mouseY, delta) -> BlazeRefinerPortrait.drawMachine(graphics, 20, 18));
                widgets.add(new SlotWidget(catalysts.get(i), x, 7) {
                    @Override public void drawStack(GuiGraphics graphics, int mouseX, int mouseY, float delta) {}
                }).drawBack(false).catalyst(true);
            } else {
                widgets.addSlot(catalysts.get(i), x, 7).catalyst(true);
            }
        }
        widgets.addTexture(EmiTexture.EMPTY_ARROW, 108 + shift, 8);
        for (int i = 0; i < outputs.size(); i++) {
            widgets.addSlot(outputs.get(i), 136 + shift + i * 19, 3).large(i == 0).recipeContext(this);
        }
        var title = getCategory().getName();
        RecipeHover.area(widgets, title, () -> batch == null ? RecipeHover.notes(title, notes)
                : RecipeHover.append(batch.body(), notes), 108 + shift, 8, 24, 17);
        int y = NOTE_Y;
        var font = Minecraft.getInstance().font;
        if (batch != null) {
            widgets.addText(MoveEarthEmiPlugin.text("batch_time", MoveEarthEmiPlugin.decimal(batch.ticks() / 20.0)),
                    INSET, y, 0xFF704419, false);
            y += LINE_HEIGHT;
        }
        if (height > NOTE_Y) {
            widgets.addDrawable(0, NOTE_Y, 2, height - NOTE_Y,
                    (g, mx, my, delta) -> g.fill(0, 0, 2, height - NOTE_Y - 2, 0xFF576D7F));
        }
        for (var note : notes) {
            for (var line : font.split(note, width - INSET)) {
                widgets.addText(line, INSET, y, TEXT, false);
                y += LINE_HEIGHT;
            }
        }
    }

    private static int equipmentShift(List<EmiIngredient> inputs, List<EmiIngredient> equipment) {
        int equipmentStart = 83 - Math.max(0, equipment.size() - 1) * 19;
        return Math.max(0, inputs.size() * 19 + 7 - equipmentStart);
    }

    private static int layoutWidth(List<EmiIngredient> inputs, List<EmiIngredient> equipment, List<EmiStack> results) {
        return WIDTH + equipmentShift(inputs, equipment) + Math.max(0, results.size() - 1) * 19;
    }

    private static int noteHeight(List<Component> notes, int width) {
        var font = Minecraft.getInstance().font;
        return NOTE_Y + notes.stream().mapToInt(note -> font.split(note, width - INSET).size() * LINE_HEIGHT).sum();
    }
}
