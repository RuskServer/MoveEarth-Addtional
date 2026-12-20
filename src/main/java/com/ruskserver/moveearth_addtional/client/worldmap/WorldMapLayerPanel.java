package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.UiSounds;
import com.ruskserver.moveearth_addtional.config.ClientDisplayConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;
import static com.ruskserver.moveearth_addtional.client.worldmap.WorldMapLayers.Layer;
import static com.ruskserver.moveearth_addtional.client.worldmap.WorldMapScreen.label;

final class WorldMapLayerPanel {
    private static final Layer[] ROWS = Layer.values();
    private static final int STEP = 19;
    private final WorldMapLayers layers;
    private int first;
    private Rect grip;
    private Layout current;
    private long lastFrame;
    private double slide;
    private boolean dismissed;

    boolean visible() { return current != null; }

    boolean contains(double x, double y) {
        return grip != null && grip.contains(x,y) || visible() && current.panel().contains(x,y);
    }

    void close() {
        current = null;
        grip = null;
        slide = 0;
        lastFrame = 0;
    }

    void dismiss() {
        close();
        dismissed = true;
    }

    WorldMapLayerPanel(WorldMapLayers layers) { this.layers = layers; }

    private record Layout(Rect panel, int count) {
        Rect row(int i) { return new Rect(panel.x()+5, panel.y()+26+i*STEP, panel.width()-10, STEP-1); }
        Rect reset() { return new Rect(panel.x()+6, panel.bottom()-24, panel.width()-12, 18); }
    }

    void draw(GuiGraphics g, Font font, int width, int height, int top, int mx, int my) {
        int count = Math.clamp((height-top-86)/STEP, 1, ROWS.length);
        first = Math.clamp(first, 0, ROWS.length-count);
        int w = Math.min(166, width-18);
        var resting = new Rect(width-18, top, 18, 32);
        if (!resting.contains(mx,my)) dismissed = false;
        boolean hover = !dismissed && (resting.contains(mx,my) || contains(mx,my));
        long now = net.minecraft.Util.getMillis();
        double step = lastFrame == 0 ? 0 : Math.clamp((now-lastFrame)/170.0, 0, 1);
        lastFrame = now;
        slide = Math.clamp(slide + (hover ? step : -step), 0, 1);
        int left = width - (int)Math.round(w * slide * slide * (3 - 2 * slide));
        grip = new Rect(left-18, top, 18, 32);
        drawPanel(g, grip);
        MoveEarthIcon.LAYERS.draw(g, grip.x()+3, top+10, 12, hover ? ACCENT : MUTED);
        if (left == width) { current = null; return; }
        var layout = new Layout(new Rect(left, top, w, 54+count*STEP), count);
        current = layout;
        var box = layout.panel();
        drawPanel(g, box);
        MoveEarthIcon.LAYERS.draw(g, box.x()+9, box.y()+6, 13, ACCENT);
        g.drawString(font, label("layers"), box.x()+28, box.y()+8, TEXT, false);
        boolean explain = false;
        for (int i=0; i<layout.count(); i++) {
            var row = layout.row(i);
            var layer = ROWS[first+i];
            boolean enabled = layers.show(layer);
            boolean locked = layers.locked(layer);
            if (row.contains(mx,my)) {
                g.fill(row.x(), row.y(), row.right(), row.bottom(), CARD_HOVER);
                explain = locked;
            }
            int color = locked ? GOLD : enabled ? ACCENT : MUTED;
            g.drawString(font, font.plainSubstrByWidth(label(layer.key).getString(), row.width()-39),
                    row.x()+6, row.y()+5, enabled ? TEXT : MUTED, false);
            int x = row.right()-26, y = row.y()+5;
            drawBorder(g, new Rect(x,y,19,9), color);
            int knob = x + (enabled ? 12 : 2);
            g.fill(knob, y+2, knob+5, y+7, color);
        }
        if (layout.count() < ROWS.length) {
            int y = box.y()+26, h = layout.count()*STEP;
            int thumb = h*layout.count()/ROWS.length;
            int thumbTop = y+(h-thumb)*first/(ROWS.length-layout.count());
            g.fill(box.right()-4, y, box.right()-2, y+h, BORDER);
            g.fill(box.right()-4, thumbTop, box.right()-2, thumbTop+thumb, ACCENT);
        }
        drawButton(g,font,layout.reset(),label("layers_reset"),ACCENT,layout.reset().contains(mx,my),layers.mask()!=0);
        if (explain) g.renderTooltip(font,label("layers_required"),mx,my);
    }

    void scroll(double amount) {
        if (current != null) first = Math.clamp(first-(int)Math.signum(amount),0,ROWS.length-current.count());
    }

    void click(double x, double y, int button) {
        var layout = current;
        if (button != 0 || layout == null || !layout.panel().contains(x,y)) return;
        int old = layers.mask();
        if (layout.reset().contains(x,y)) layers.reset();
        for (int i=0; i<layout.count(); i++) {
            if (layout.row(i).contains(x,y)) layers.toggle(ROWS[first+i]);
        }
        if (old != layers.mask()) {
            UiSounds.click();
            ClientDisplayConfig.HIDDEN_MAP_LAYERS.set(layers.mask());
            ClientDisplayConfig.SPEC.save();
        }
    }
}
