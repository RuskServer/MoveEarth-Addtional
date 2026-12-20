package com.ruskserver.moveearth_addtional.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Shared visual language for MoveEarth's custom, render-driven screens.
 *
 * <p>The helpers deliberately do not create vanilla widgets. Screens retain
 * ownership of focus and input while drawing a consistent panel, card and
 * control vocabulary.</p>
 */
public final class MoveEarthUi {
    public static final int TEXT = 0xFFF0F5FB;
    public static final int MUTED = 0xFFABB8C8;
    public static final int SIDEBAR = 0xFF101720;
    public static final int PANEL = 0xFF141A23;
    public static final int CARD = 0xFF1B2430;
    public static final int CARD_HOVER = 0xFF283543;
    public static final int CARD_SELECTED = 0xFF263C51;
    public static final int BORDER = 0xFF46566A;
    public static final int BORDER_HOVER = 0xFF647B93;
    public static final int DISABLED = 0xFF77869A;
    public static final int TRACK = 0xFF232D3A;
    public static final int BAR_BACKGROUND = 0xFF0C1015;

    public static final int ACCENT = 0xFF5DCBFF;
    public static final int SUCCESS = 0xFF68E09B;
    public static final int DANGER = 0xFFFF6577;
    public static final int GOLD = 0xFFFFB454;

    private static final int WORLD_BACKDROP = 0x70090D13;
    private static final int BACKGROUND_TOP = 0xFF090D13;
    private static final int BACKGROUND_BOTTOM = 0xFF101721;

    public static Rect centeredPanel(int width, int height, int maxWidth, int maxHeight) {
        int w = MoveEarthUiMath.panelExtent(width, maxWidth);
        int h = MoveEarthUiMath.panelExtent(height, maxHeight);
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }

    private MoveEarthUi() {
    }

    /** Dashboard navigation: selected marker, pictogram, optional text and an attention badge. */
    public static void drawNavigationItem(GuiGraphics graphics, Font font, Rect bounds, MoveEarthIcon icon,
                                          Component label, boolean selected, boolean hovered, int badge) {
        if (hovered && !selected) UiSounds.hoveredControl(bounds);
        if (selected || hovered) graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
                selected ? CARD_SELECTED : CARD_HOVER);
        if (selected) graphics.fill(bounds.x(), bounds.y() + 3, bounds.x() + 2, bounds.bottom() - 3, ACCENT);
        int size = Math.max(6, Math.min(16, bounds.height() - 8));
        icon.draw(graphics, bounds.x() + 6, bounds.y() + (bounds.height() - size) / 2, size,
                selected ? ACCENT : hovered ? TEXT : MUTED);
        if (bounds.width() > 40) {
            int badgeWidth = badge > 0 ? 23 : 0;
            graphics.drawString(font, font.plainSubstrByWidth(label.getString(), Math.max(1, bounds.width() - 33 - badgeWidth)),
                    bounds.x() + 30, bounds.y() + (bounds.height() - 8) / 2, selected ? TEXT : MUTED, false);
            if (badge > 0) {
                String count = badge > 99 ? "99+" : Integer.toString(badge);
                graphics.fill(bounds.right() - 24, bounds.y() + (bounds.height() - 14) / 2,
                        bounds.right() - 3, bounds.y() + (bounds.height() + 14) / 2, 0xFF463125);
                drawCenteredText(graphics, font, count, bounds.right() - 13, bounds.y() + (bounds.height() - 8) / 2, GOLD);
            }
        } else if (badge > 0) graphics.fill(bounds.right() - 5, bounds.y() + 3, bounds.right() - 2, bounds.y() + 6, GOLD);
    }

    public static void drawIconButton(GuiGraphics graphics, Font font, Rect bounds, MoveEarthIcon icon,
                                      Component label, int accent, boolean hovered, boolean enabled) {
        drawButton(graphics, font, bounds, Component.empty(), accent, hovered, enabled);
        drawIconLabel(graphics, font, bounds, icon, label, buttonTextColor(accent, enabled));
    }

    public static void drawIconTab(GuiGraphics graphics, Font font, Rect bounds, MoveEarthIcon icon,
                                   Component label, boolean selected, boolean hovered) {
        drawTab(graphics, font, bounds, Component.empty(), selected, hovered);
        drawIconLabel(graphics, font, bounds, icon, label, selected ? ACCENT : TEXT);
    }

    private static void drawIconLabel(GuiGraphics graphics, Font font, Rect bounds, MoveEarthIcon icon,
                                      Component label, int color) {
        String text = font.plainSubstrByWidth(label.getString(), Math.max(1, bounds.width() - 32));
        int left = bounds.x() + (bounds.width() - font.width(text) - 18) / 2;
        icon.draw(graphics, left, bounds.y() + (bounds.height() - 12) / 2, 12, color);
        graphics.drawString(font, text, left + 18, bounds.y() + (bounds.height() - 8) / 2, color, false);
    }

    /** Centered UI labels share the same shadow-free rendering as left-aligned body text. */
    public static void drawCenteredText(GuiGraphics graphics, Font font, Component label, int x, int y, int color) {
        var text = label.getVisualOrderText();
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    private static void drawCenteredText(GuiGraphics graphics, Font font, String label, int x, int y, int color) {
        graphics.drawString(font, label, x - font.width(label) / 2, y, color, false);
    }

    /** Keep the world visible around an in-game screen's content panel. */
    public static void drawBackground(GuiGraphics graphics, int width, int height) {
        if (Minecraft.getInstance().level != null) {
            graphics.fill(0, 0, width, height, WORLD_BACKDROP);
        } else {
            drawOpaqueBackground(graphics, width, height);
        }
    }

    public static void drawOpaqueBackground(GuiGraphics graphics, int width, int height) {
        graphics.fillGradient(0, 0, width, height, BACKGROUND_TOP, BACKGROUND_BOTTOM);
    }

    public static void drawPanel(GuiGraphics graphics, Rect bounds) {
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), PANEL);
        drawBorder(graphics, bounds, BORDER);
    }

    public static void drawCard(GuiGraphics graphics, Rect bounds, int accent,
                                boolean selected, boolean hovered) {
        if (hovered && !selected) UiSounds.hoveredControl(bounds);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
                selected ? CARD_SELECTED : hovered ? CARD_HOVER : CARD);
        graphics.fill(bounds.x(), bounds.y(), bounds.x() + (selected ? 4 : 2), bounds.bottom(),
                selected ? accent : BORDER);
        drawBorder(graphics, bounds, selected ? accent : hovered ? BORDER_HOVER : BORDER);
    }

    public static void drawButton(GuiGraphics graphics, Font font, Rect bounds, Component label,
                                  int accent, boolean hovered, boolean enabled) {
        if (hovered && enabled) UiSounds.hoveredControl(bounds);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
                hovered && enabled ? CARD_HOVER : CARD);
        graphics.fill(bounds.x(), bounds.y(), bounds.x() + 3, bounds.bottom(),
                enabled ? accent : DISABLED);
        drawBorder(graphics, bounds, enabled && (hovered || accent == DANGER) ? accent : BORDER);
        int textY = bounds.y() + Math.max(1, (bounds.height() - 8) / 2);
        drawCenteredText(graphics, font, label, bounds.x() + bounds.width() / 2, textY,
                buttonTextColor(accent, enabled));
    }

    private static int buttonTextColor(int accent, boolean enabled) {
        if (!enabled) return MUTED;
        return accent == DANGER ? DANGER : TEXT;
    }

    /**
     * One option of a segmented choice. The selected option uses the same selected-card treatment as
     * /pvp loadout cards; a disabled but selected option stays visible so the current value is still readable.
     */
    public static void drawChoice(GuiGraphics graphics, Font font, Rect bounds, Component label,
                                  int accent, boolean selected, boolean hovered, boolean enabled) {
        boolean active = hovered && enabled && !selected;
        if (active) UiSounds.hoveredControl(bounds);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
                selected ? CARD_SELECTED : active ? CARD_HOVER : CARD);
        drawBorder(graphics, bounds, selected ? (enabled ? accent : BORDER_HOVER) : active ? BORDER_HOVER : BORDER);
        int textY = bounds.y() + Math.max(1, (bounds.height() - 8) / 2);
        int color = !enabled ? (selected ? MUTED : DISABLED) : selected ? accent : TEXT;
        drawCenteredText(graphics, font, label, bounds.x() + bounds.width() / 2, textY, color);
    }

    /** Equal-width slot {@code index} of {@code count} across {@code row}, separated by {@code gap} pixels. */
    public static Rect slot(Rect row, int index, int count, int gap) {
        int safeCount = Math.max(1, count);
        int width = Math.max(1, (row.width() - gap * (safeCount - 1)) / safeCount);
        return new Rect(row.x() + index * (width + gap), row.y(), width, row.height());
    }

    /** Draws word-wrapped text and returns the height it used. */
    public static int drawWrapped(GuiGraphics graphics, Font font, Component text, int x, int y,
                                  int width, int color) {
        int lineY = y;
        for (var line : font.split(text, Math.max(1, width))) {
            graphics.drawString(font, line, x, lineY, color, false);
            lineY += LINE_HEIGHT;
        }
        return lineY - y;
    }

    public static int wrappedHeight(Font font, Component text, int width) {
        return font.split(text, Math.max(1, width)).size() * LINE_HEIGHT;
    }

    public static final int LINE_HEIGHT = 10;

    public static void drawTab(GuiGraphics graphics, Font font, Rect bounds, Component label,
                               boolean selected, boolean hovered) {
        if (hovered && !selected) UiSounds.hoveredControl(bounds);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
                selected ? CARD_SELECTED : hovered ? CARD_HOVER : CARD);
        graphics.fill(bounds.x(), bounds.bottom() - 3, bounds.right(), bounds.bottom(),
                selected ? ACCENT : BORDER);
        int textY = bounds.y() + Math.max(1, (bounds.height() - 8) / 2);
        drawCenteredText(graphics, font, label, bounds.x() + bounds.width() / 2, textY,
                selected ? ACCENT : TEXT);
    }

    public static void drawClose(GuiGraphics graphics, Font font, Rect bounds, boolean hovered) {
        if (hovered) UiSounds.hoveredControl(bounds);
        drawCenteredText(graphics, font, "×", bounds.x() + bounds.width() / 2,
                bounds.y() + Math.max(1, (bounds.height() - 8) / 2), hovered ? DANGER : MUTED);
    }

    public static void drawModalBackdrop(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, 0xA0000000);
    }

    public static void drawToast(GuiGraphics graphics, Font font, int screenWidth, int screenHeight,
                                 Component message, int accent) {
        int toastWidth = Math.min(screenWidth - 24, Math.max(150, font.width(message) + 28));
        Rect bounds = new Rect((screenWidth - toastWidth) / 2, screenHeight - 42, toastWidth, 26);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), PANEL);
        graphics.fill(bounds.x(), bounds.y(), bounds.x() + 3, bounds.bottom(), accent);
        drawBorder(graphics, bounds, accent);
        drawCenteredText(graphics, font, message, bounds.x() + bounds.width() / 2, bounds.y() + 9, TEXT);
    }

    public static void drawScrollbar(GuiGraphics graphics, Rect track, int viewportHeight,
                                     int contentHeight, int scrollOffset) {
        if (contentHeight <= viewportHeight || viewportHeight <= 0) return;

        int maxScroll = contentHeight - viewportHeight;
        int thumbHeight = Math.max(20, (int) ((float) viewportHeight / contentHeight * track.height()));
        int clampedOffset = MoveEarthUiMath.clamp(scrollOffset, 0, maxScroll);
        int thumbY = track.y() + (int) ((float) clampedOffset / maxScroll * (track.height() - thumbHeight));
        graphics.fill(track.x(), track.y(), track.right(), track.bottom(), TRACK);
        graphics.fill(track.x(), thumbY, track.right(), thumbY + thumbHeight, BORDER_HOVER);
    }

    public static void drawBorder(GuiGraphics graphics, Rect bounds, int color) {
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.y() + 1, color);
        graphics.fill(bounds.x(), bounds.bottom() - 1, bounds.right(), bounds.bottom(), color);
        graphics.fill(bounds.x(), bounds.y() + 1, bounds.x() + 1, bounds.bottom() - 1, color);
        graphics.fill(bounds.right() - 1, bounds.y() + 1, bounds.right(), bounds.bottom() - 1, color);
    }

    public static int scroll(int current, double wheelDelta, int step, int contentHeight, int viewportHeight) {
        return MoveEarthUiMath.scroll(current, wheelDelta, step, contentHeight, viewportHeight);
    }

    public record Rect(int x, int y, int width, int height) {
        public Rect {
            if (width < 0 || height < 0) {
                throw new IllegalArgumentException("UI rectangle dimensions must be non-negative");
            }
        }

        public int right() {
            return x + width;
        }

        public int bottom() {
            return y + height;
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }
    }
}
