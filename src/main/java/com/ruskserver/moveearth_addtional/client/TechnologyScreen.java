package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.client.ui.UiSounds;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_S2HubSnapshotPacket;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

public final class TechnologyScreen extends Screen implements SuppressesChatOverlay {
    static final Component TITLE = Component.translatable("screen.moveearth_addtional.s2.page.technology");
    private static final Component OVERALL = Component.translatable("screen.moveearth_addtional.industrial_tree.overall");
    private static final Component BACK = Component.translatable("screen.moveearth_addtional.territory.back");
    private final S2HubScreen nation;
    private final TechnologyView view = new TechnologyView();
    private int refreshTicks = 40;

    TechnologyScreen(S2HubScreen nation) {
        super(TITLE);
        this.nation = nation;
    }

    public static void handleSnapshot(TechnologyPackets.Snapshot packet) {
        Minecraft client = Minecraft.getInstance();
        if (client.screen instanceof TechnologyScreen screen) {
            screen.view.accept(packet);
        } else if (packet.focus() >= 0 && client.screen instanceof S2HubScreen hub && hub.canOpenTechnology()) {
            var screen = new TechnologyScreen(hub);
            screen.view.accept(packet);
            client.setScreen(screen);
        }
    }

    void updateNation(S2C_S2HubSnapshotPacket packet) {
        nation.update(packet);
        if (!nation.canOpenTechnology()) onClose();
    }

    @Override
    public void tick() {
        if (++refreshTicks >= 40) {
            refreshTicks = 0;
            view.request();
        }
    }

    private record Layout(Rect panel, Rect back, Rect content) {
        static Layout calculate(int width, int height, int backWidth) {
            int w = Math.max(1, Math.min(1180, width - 20));
            int h = Math.max(1, Math.min(570, height - 20));
            var panel = new Rect((width - w) / 2, (height - h) / 2, w, h);
            int buttonWidth = Math.min(backWidth, w / 2);
            var back = new Rect(panel.right() - buttonWidth - 12, panel.y() + 9, buttonWidth, 20);
            var content = new Rect(panel.x() + 12, panel.y() + 58, Math.max(0, w - 24), Math.max(0, h - 70));
            return new Layout(panel, back, content);
        }
    }

    private void drawProgress(GuiGraphics graphics, int x, int y, int width, String name,
                              TechnologyView.Progress progress, int color) {
        if (progress == null || width < 30) return;
        String value = progress.summary();
        int remaining = width - font.width(value) - 5;
        if (remaining > 0) graphics.drawString(font, font.plainSubstrByWidth(name, remaining), x, y, MUTED, false);
        graphics.drawString(font, font.plainSubstrByWidth(value, width), x + Math.max(0, width - font.width(value)), y, color, false);
        graphics.fill(x, y + 12, x + width, y + 14, BORDER);
        if (progress.done() > 0) graphics.fill(x, y + 12, x + width * progress.done() / progress.total(), y + 14, color);
    }

    private Rect goalButton(Layout layout, Component label) {
        int space = layout.back().x() - layout.panel().x() - font.width(title) - 34;
        int w = Math.min(space, font.width(label)+22);
        return new Rect(layout.back().x()-6-w, layout.back().y(), Math.max(0,w), layout.back().height());
    }

    private Layout layout() {
        return Layout.calculate(width, height, font.width(BACK) + 22);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackground(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        Layout layout = layout();
        Rect panel = layout.panel();
        drawPanel(graphics, panel);
        int titleWidth = Math.max(0, layout.back().x() - panel.x() - 24);
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), titleWidth),
                panel.x() + 12, panel.y() + 15, TEXT, false);
        drawButton(graphics, font, layout.back(), BACK, ACCENT, layout.back().contains(mouseX, mouseY), true);
        Rect content = layout.content();
        int half = (content.width() - 16) / 2;
        drawProgress(graphics, content.x(), panel.y() + 36, half, view.currentLabel(), view.current(), ACCENT);
        drawProgress(graphics, content.right() - half, panel.y() + 36, half, OVERALL.getString(), view.overall(), SUCCESS);
        view.render(graphics, font, content, mouseX, mouseY);
        Component goal = view.offscreenGoal(layout.content());
        if (goal != null) {
            Rect button = goalButton(layout, goal);
            if (button.width() >= 45) drawButton(graphics, font, button,
                    Component.literal(font.plainSubstrByWidth(goal.getString(), button.width()-12)),
                    GOLD, button.contains(mouseX,mouseY), true);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        Layout layout = layout();
        if (button == 0 && layout.back().contains(x, y)) {
            UiSounds.click();
            onClose();
            return true;
        }
        Component goal = view.offscreenGoal(layout.content());
        if (button == 0 && goal != null) {
            Rect jump = goalButton(layout, goal);
            if (jump.width() >= 45 && jump.contains(x,y)) {
                view.jumpToGoal(layout.content());
                return true;
            }
        }
        return view.click(layout.content(), x, y, button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return view.drag(layout().content(), button, dx, dy) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return view.release(button) || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return view.scroll(layout().content(), x, y, horizontal, vertical)
                || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(nation);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
