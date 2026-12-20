package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

import static com.ruskserver.moveearth_addtional.client.worldmap.WorldMapScreen.LABEL;
import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

final class WorldMapNoteScreen extends Screen {
    @FunctionalInterface
    interface SaveNote {
        void save(Shape shape, Visibility visibility, String label);
    }

    private final WorldMapScreen parent;
    private final List<BlockPos> points;
    private final Note previous;
    private final boolean canShare;
    private final SaveNote save;
    private final Runnable confirm;
    private EditBox text;
    private Shape shape;
    private Visibility visibility;

    WorldMapNoteScreen(WorldMapScreen parent, List<BlockPos> points, Note previous, boolean canShare, SaveNote save) {
        super(Component.translatable(LABEL + (previous == null ? "add_note" : "edit_note")));
        this.parent = parent;
        this.points = points;
        this.previous = previous;
        this.canShare = canShare;
        this.save = save;
        this.confirm = null;
        this.shape = previous == null ? Shape.PIN : previous.shape();
        this.visibility = previous == null ? Visibility.PERSONAL : previous.visibility();
    }

    WorldMapNoteScreen defaults(Shape shape, Visibility visibility) {
        if (previous == null) {
            this.shape = shape;
            this.visibility = visibility;
        }
        return this;
    }

    WorldMapNoteScreen(WorldMapScreen parent, Component title, Runnable confirm) {
        super(title);
        this.parent = parent;
        this.points = List.of();
        this.previous = null;
        this.canShare = false;
        this.save = null;
        this.confirm = confirm;
    }

    @Override
    protected void init() {
        if (confirm != null) return;
        var panel = panel();
        String value = text != null ? text.getValue() : previous != null ? previous.label() : "";
        text = new EditBox(font, panel.x() + 14, panel.y() + 33, panel.width() - 28, 20,
                Component.translatable(LABEL + "note_label"));
        text.setMaxLength(MAX_LABEL);
        text.setValue(value);
        text.setHint(Component.translatable(LABEL + "note_label"));
        addRenderableWidget(text);
        setInitialFocus(text);
    }

    private Rect panel() {
        int panelWidth = Math.min(312, width - 16);
        int panelHeight = confirm == null ? 122 : 81;
        return new Rect((width - panelWidth) / 2, (height - panelHeight) / 2, panelWidth, panelHeight);
    }

    private Rect left(Rect panel, int y) {
        return new Rect(panel.x() + 14, panel.y() + y, (panel.width() - 32) / 2, 20);
    }

    private Rect right(Rect panel, int y) {
        int controlWidth = (panel.width() - 32) / 2;
        return new Rect(panel.right() - 14 - controlWidth, panel.y() + y, controlWidth, 20);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        MoveEarthUi.drawBackground(graphics, width, height);
        var panel = panel();
        MoveEarthUi.drawPanel(graphics, panel);
        if (confirm == null) {
            graphics.drawString(font, title, panel.x() + 14, panel.y() + 13, MoveEarthUi.TEXT, false);
            draw(graphics, left(panel, 62), LABEL + shape.name().toLowerCase(Locale.ROOT), mouseX, mouseY,
                    previous == null, MoveEarthUi.ACCENT);
            draw(graphics, right(panel, 62), LABEL + visibility.name().toLowerCase(Locale.ROOT), mouseX, mouseY,
                    previous == null && canShare, MoveEarthUi.ACCENT);
        } else {
            graphics.drawWordWrap(font, title, panel.x() + 14, panel.y() + 12, panel.width() - 28, MoveEarthUi.TEXT);
        }
        int bottom = panel.height() - 30;
        draw(graphics, left(panel, bottom), "gui.cancel", mouseX, mouseY, true, MoveEarthUi.MUTED);
        draw(graphics, right(panel, bottom), confirm == null ? LABEL + "save" : LABEL + "confirm", mouseX, mouseY,
                confirm != null || !text.getValue().isBlank(), confirm == null ? MoveEarthUi.ACCENT : MoveEarthUi.DANGER);
        super.render(graphics, mouseX, mouseY, tick);
    }

    private void draw(GuiGraphics graphics, Rect bounds, String key, int mx, int my, boolean enabled, int accent) {
        MoveEarthUi.drawButton(graphics, font, bounds, Component.translatable(key), accent, bounds.contains(mx, my), enabled);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        var panel = panel();
        int bottom = panel.height() - 30;
        if (left(panel, bottom).contains(x, y)) {
            onClose();
            return true;
        }
        if (right(panel, bottom).contains(x, y)) {
            if (confirm != null) {
                confirm.run();
                onClose();
            } else if (!text.getValue().isBlank()) {
                save.save(shape, visibility, text.getValue());
                onClose();
            }
            return true;
        }
        if (confirm == null && previous == null && left(panel, 62).contains(x, y)) {
            var available = points.size() >= 3 ? List.of(Shape.PIN, Shape.TEXT, Shape.LINE, Shape.AREA)
                    : points.size() == 2 ? List.of(Shape.PIN, Shape.TEXT, Shape.LINE) : List.of(Shape.PIN, Shape.TEXT);
            shape = available.get((available.indexOf(shape) + 1) % available.size());
            return true;
        }
        if (confirm == null && previous == null && canShare && right(panel, 62).contains(x, y)) {
            visibility = visibility == Visibility.PERSONAL ? Visibility.NATION : Visibility.PERSONAL;
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    WorldMapScreen map() { return parent; }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
