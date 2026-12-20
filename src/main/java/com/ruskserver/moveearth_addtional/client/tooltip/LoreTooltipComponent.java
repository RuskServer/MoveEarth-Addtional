package com.ruskserver.moveearth_addtional.client.tooltip;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LoreTooltipComponent implements ClientTooltipComponent {
    private static final int PAD = 4;
    private static final int GAP = 6;
    private static final int PREFERRED_WIDTH = 190;
    private static final int KEY_PADDING = 2;
    private static final float KEY_TEXT_SCALE = 0.85F;

    record Content(Component technology, Component mass, Component flavor, List<Component> instructions,
                   boolean hasControls, int maxWidth, boolean extraLines) implements TooltipComponent {}

    private final int width;
    private final int lineHeight;
    private final int technologyWidth;
    private final boolean stacked;
    private final TextBlock technologyLabel;
    private final TextBlock technology;
    private final TextBlock massLabel;
    private final TextBlock mass;
    private final TextBlock flavor;
    private final List<TextBlock> instructions;
    private final boolean hasControls;
    private final boolean extraLines;
    private final Component shift = MoveEarthItemLore.text("shift");
    private final TextBlock hint;
    private final TextBlock controlsLabel;
    private final int keyWidth;
    private final int keyHeight;
    private final int statsHeight;

    @SubscribeEvent
    public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(MachineTooltip.class, tip -> tip);
        event.register(Stat.class, stat -> new CompactStat(stat, Minecraft.getInstance().font));
        event.register(Content.class, content -> new LoreTooltipComponent(content, Minecraft.getInstance().font));
    }

    private LoreTooltipComponent(Content content, Font font) {
        width = Math.min(PREFERRED_WIDTH, content.maxWidth());
        lineHeight = font.lineHeight + 1;
        hasControls = content.hasControls();
        extraLines = content.extraLines();
        int inner = Math.max(1, width - 2 * PAD);
        var technologyTitle = MoveEarthItemLore.text("technology");
        var massTitle = MoveEarthItemLore.text("weight");
        int reservedMass = Math.max(38, Math.max(font.width(massTitle), font.width(content.mass())));
        int desiredTechnology = Math.max(font.width(technologyTitle), font.width(content.technology()));
        stacked = inner < reservedMass + GAP + Math.min(desiredTechnology, 60);
        technologyWidth = stacked ? inner : inner - reservedMass - GAP;
        int massWidth = stacked ? inner : reservedMass;
        technologyLabel = wrap(font, technologyTitle, technologyWidth);
        technology = wrap(font, content.technology(), technologyWidth);
        massLabel = wrap(font, massTitle, massWidth);
        mass = wrap(font, content.mass(), massWidth);
        int techHeight = height(technologyLabel) + height(technology);
        int massHeight = height(massLabel) + height(mass);
        statsHeight = 2 * PAD + (stacked ? techHeight + PAD + massHeight : Math.max(techHeight, massHeight));
        flavor = wrap(font, content.flavor(), inner);
        instructions = content.instructions().stream().map(step -> wrap(font, step, inner - PAD)).toList();
        controlsLabel = wrap(font, MoveEarthItemLore.text("controls"), inner);
        keyWidth = (int) Math.ceil(font.width(shift) * KEY_TEXT_SCALE) + 2 * KEY_PADDING;
        keyHeight = (int) Math.ceil(font.lineHeight * KEY_TEXT_SCALE) + 2 * KEY_PADDING;
        hint = wrap(font, MoveEarthItemLore.text("hint"),
                inner > keyWidth + GAP + 14 ? inner - keyWidth - GAP : inner);
    }

    @Override
    public int getWidth(Font font) {
        return width;
    }

    @Override
    public int getHeight() {
        int height = PAD + statsHeight + GAP + height(flavor) + PAD;
        if (hasControls) {
            height += GAP + 1;
            if (instructions.isEmpty()) {
                int hintHeight = height(hint);
                height += inlineHint() ? Math.max(keyHeight, hintHeight) : keyHeight + PAD + hintHeight;
            } else {
                height += height(controlsLabel) + 2;
                for (TextBlock instruction : instructions) height += height(instruction) + 2;
            }
        }
        return height + (extraLines ? PAD : 0);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        int stats = y + PAD;
        card(graphics, x, stats, width, statsHeight);
        int techX = x + PAD;
        int techY = stats + PAD;
        int massX = stacked ? techX : techX + technologyWidth + GAP;
        int massY = stacked ? techY + height(technologyLabel) + height(technology) + PAD : techY;
        if (!stacked) {
            graphics.fill(massX - GAP / 2, techY, massX - GAP / 2 + 1,
                    stats + statsHeight - PAD, MoveEarthUi.BORDER);
        }
        draw(graphics, font, technologyLabel, techX, techY, MoveEarthUi.MUTED);
        draw(graphics, font, technology, techX, techY + height(technologyLabel), MoveEarthUi.TEXT);
        draw(graphics, font, massLabel, massX, massY, MoveEarthUi.MUTED);
        draw(graphics, font, mass, massX, massY + height(massLabel), MoveEarthUi.TEXT);

        int cursor = stats + statsHeight + GAP;
        draw(graphics, font, flavor, techX, cursor, MoveEarthUi.MUTED);
        if (!hasControls) return;
        cursor += height(flavor) + PAD;
        graphics.fill(x, cursor, x + width, cursor + 1, MoveEarthUi.BORDER);
        cursor += GAP;
        if (instructions.isEmpty()) {
            boolean inline = inlineHint();
            int glyphHeight = font.lineHeight - 1;
            int hintX = inline ? techX + keyWidth + GAP : techX;
            int hintY = inline ? cursor + Math.max(0, (keyHeight - lineHeight) / 2)
                    : cursor + keyHeight + PAD;
            int keyY = inline ? hintY + (glyphHeight - keyHeight) / 2 : cursor;
            MoveEarthUi.drawBorder(graphics, new MoveEarthUi.Rect(techX, keyY, keyWidth, keyHeight),
                    MoveEarthUi.BORDER);
            // Font widths include the final glyph advance, and line height includes a blank row.
            int textX = Math.round((keyWidth - (font.width(shift) - 1) * KEY_TEXT_SCALE) / 2);
            int textY = Math.round((keyHeight - glyphHeight * KEY_TEXT_SCALE) / 2);
            graphics.pose().pushPose();
            graphics.pose().translate(techX + textX, keyY + textY, 0);
            graphics.pose().scale(KEY_TEXT_SCALE, KEY_TEXT_SCALE, 1);
            graphics.drawString(font, shift, 0, 0, MoveEarthUi.TEXT, false);
            graphics.pose().popPose();
            draw(graphics, font, hint, hintX, hintY, MoveEarthUi.MUTED);
            return;
        }
        draw(graphics, font, controlsLabel, techX, cursor, MoveEarthUi.TEXT);
        cursor += height(controlsLabel) + 2;
        for (TextBlock instruction : instructions) {
            draw(graphics, font, instruction, techX + PAD, cursor, MoveEarthUi.MUTED);
            cursor += height(instruction) + 2;
        }
    }

    private boolean inlineHint() {
        return width - 2 * PAD > keyWidth + GAP + 14;
    }

    private int height(TextBlock text) {
        return text.lines().size() * lineHeight;
    }

    private static TextBlock wrap(Font font, Component text, int width) {
        return new TextBlock(font.split(text, Math.max(1, width)));
    }

    private static void card(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, MoveEarthUi.CARD);
        graphics.fill(x, y, x + width, y + 1, MoveEarthUi.BORDER);
    }

    record Stat(Component label, Component value, int maxWidth) implements TooltipComponent {}

    private static final class CompactStat implements ClientTooltipComponent {
        private final int width;
        private final int height;
        private final int valueX;
        private final int valueY;
        private final TextBlock label;
        private final TextBlock value;

        CompactStat(Stat stat, Font font) {
            int labelWidth = font.width(stat.label());
            int valueWidth = font.width(stat.value());
            width = Math.min(stat.maxWidth(), Math.max(92, labelWidth + valueWidth + 2 * PAD + 2 * GAP));
            int inner = width - 2 * PAD;
            boolean stacked = inner < labelWidth + valueWidth + GAP;
            label = wrap(font, stat.label(), inner);
            value = wrap(font, stat.value(), inner);
            valueX = stacked ? PAD : width - PAD - valueWidth;
            valueY = stacked ? label.lines().size() * (font.lineHeight + 1) : 0;
            height = 4 * PAD + valueY + value.lines().size() * (font.lineHeight + 1);
        }

        @Override public int getWidth(Font font) { return width; }
        @Override public int getHeight() { return height; }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            card(graphics, x, y + PAD, width, height - 2 * PAD);
            draw(graphics, font, label, x + PAD, y + 2 * PAD, MoveEarthUi.MUTED);
            draw(graphics, font, value, x + valueX, y + 2 * PAD + valueY, MoveEarthUi.TEXT);
        }
    }

    private static void draw(GuiGraphics graphics, Font font, TextBlock text, int x, int y, int color) {
        for (FormattedCharSequence line : text.lines()) {
            graphics.drawString(font, line, x, y, color, false);
            y += font.lineHeight + 1;
        }
    }

    private record TextBlock(List<FormattedCharSequence> lines) {}
}
