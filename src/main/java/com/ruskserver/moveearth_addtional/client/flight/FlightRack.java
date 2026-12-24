package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.flight.FlightPackets.Group;
import com.ruskserver.moveearth_addtional.flight.FlightPackets.WeaponStatus;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.WeakHashMap;

final class FlightRack {
    private static final int WHITE = 0xfffaffff;
    private final WeakHashMap<CannonDesign, Profile> profiles = new WeakHashMap<>();
    private CannonDesign selected;
    private int index;
    private long changed;
    private float from;

    CannonDesign selected() { return selected; }

    void reset() {
        selected = null;
        changed = 0;
        index = 0;
        if (!profiles.isEmpty()) profiles.clear();
    }

    void sync(WeaponStatus status) {
        if (selected == null) return;
        for (int i = 0; i < status.groups().size(); i++) {
            if (selected.equals(status.groups().get(i).design())) {
                index = i + 1;
                return;
            }
        }
        reset();
    }

    void next(WeaponStatus status) {
        select(status, (index + 1) % (status.groups().size() + 1));
    }

    void select(WeaponStatus status, int slot) {
        if (status.groups().size() < 2 || slot < 0 || slot > status.groups().size() || slot == index) return;
        long now = Util.getMillis();
        from = cursor(progress(now));
        index = slot;
        selected = index == 0 ? null : status.groups().get(index - 1).design();
        changed = now;
    }

    private float progress(long now) {
        float t = Math.clamp((now - changed) / 190f, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    private float cursor(float t) { return from + (index - from) * t; }

    void draw(GuiGraphics g, Font font, WeaponStatus status, int right, int bottom, Component key) {
        var groups = status.groups();
        boolean multi = groups.size() > 1;
        Group active = multi && index == 0 ? null : groups.get(Math.max(0, index - 1));
        float t = progress(Util.getMillis());
        int baseline = bottom - (multi ? 33 : 2);
        int width = Math.min(196, g.guiWidth() / 2 - 14);
        int loaded = active == null ? status.loaded() : active.loaded();
        int reserve = active == null ? status.reserve() : active.reserve();
        var label = active == null ? Component.translatable("flight.moveearth_addtional.hud.all")
                : Component.literal(active.design().caliber() + " mm  ×" + active.count());
        String amount = reserve < 0 ? "∞" : Integer.toString(reserve);
        String primary = loaded < 0 ? amount : Integer.toString(loaded);
        String stock = loaded < 0 ? "" : "/ " + amount;
        int split = right - font.width(stock) - (stock.isEmpty() ? 0 : 5);
        float scale = Math.min(2f, (width - font.width(stock) - 48f) / font.width(primary));
        int left = split - Math.round(font.width(primary) * scale);
        if (!stock.isEmpty()) g.drawString(font, stock, split + 5, baseline - 9, 0xffd3dde4, true);
        g.pose().pushPose();
        g.pose().translate(left, baseline - 8 * scale, 0);
        g.pose().scale(scale, scale, 1);
        int ammoColor = (loaded < 0 ? reserve : loaded) == 0
                ? (loaded == 0 && reserve != 0 ? MoveEarthUi.GOLD : MoveEarthUi.DANGER) : WHITE;
        g.drawString(font, primary, 0, 0, ammoColor, true);
        g.pose().popPose();
        g.drawString(font, label, right - font.width(label), baseline - 29, WHITE, true);
        int end = Math.min(left, right - font.width(label)) - 10;
        var main = active == null ? groups.getFirst() : active;
        int span = Math.max(24, end - right + width);
        icon(g, main, end - span / 2 - Math.round(9 * (1 - t)), baseline - 15, span, 24, WHITE);
        if (!multi) return;

        int count = groups.size() + 1;
        String shortcut = "[" + key.getString() + "]";
        int hint = count > 10 ? Math.min(38, font.width(shortcut) + 6) : 0;
        int visible = Math.min(count, Math.max(1, (width - hint) / 14));
        int start = Math.clamp(index - visible / 2, 0, count - visible);
        int step = Math.min(44, (width - hint) / visible);
        int x = right - visible * step;
        float cursor = Math.clamp(cursor(t) - start, 0f, visible - 1f);
        if (font.width(shortcut) < hint) g.drawString(font, shortcut, x - hint, bottom - 13, MoveEarthUi.ACCENT, true);
        for (int i = 0; i < visible; i++) {
            int slot = i + start, cx = x + step * i + step / 2;
            float emphasis = Math.max(0, 1 - Math.abs(i - cursor));
            int cy = bottom - 19 - Math.round(emphasis * 2);
            int color = slot == index ? WHITE : 0xbddde6ea;
            if (slot == 0) {
                for (int row = -1; row <= 1; row++)
                    g.fill(cx - 6 + row, cy + row * 3, cx + 6 + row, cy + row * 3 + 2, color);
            } else {
                icon(g, groups.get(slot - 1), cx, cy, step - 5 + Math.round(3 * emphasis), 10, color);
            }
            String number = Integer.toString(slot);
            g.drawString(font, number, cx - font.width(number) / 2, bottom - 10, color, true);
            g.fill(cx - step / 2 + 1, bottom, cx + step / 2 - 1, bottom + 1, 0x77ffffff);
        }
        int bar = x + Math.round(cursor * step);
        g.fill(bar + 1, bottom - 1, bar + step - 1, bottom + 1, MoveEarthUi.ACCENT);
    }

    private void icon(GuiGraphics g, Group group, int x, int y, int w, int h, int color) {
        var profile = profiles.computeIfAbsent(group.design(), Profile::new);
        profile.draw(g, x + 1, y + 1, w, h, 0x99111b22);
        profile.draw(g, x, y, w, h, color);
    }

    // Cache the side elevation as runs of identical columns. No model rendering in the HUD pass.
    private static final class Profile {
        private static final int N = 128;
        private final int[] top = new int[N], bottom = new int[N], next = new int[N];
        private final double aspect;
        private final double seam;

        Profile(CannonDesign design) {
            var mesh = CannonMesh.of(design);
            var box = mesh.bounds;
            seam = design.chamber() / box.getXsize();
            aspect = box.getYsize() / box.getXsize();
            Arrays.fill(top, N);
            for (var face : mesh.faces) {
                var vertices = face.vertices();
                var a = vertices.getLast();
                for (var b : vertices) {
                    double x0 = (a.x - box.minX) * N / box.getXsize();
                    double x1 = (b.x - box.minX) * N / box.getXsize();
                    int start = (int) Math.ceil(Math.min(x0, x1) - .5);
                    for (int x = start; x + .5 < Math.max(x0, x1); x++) {
                        double height = a.y + (b.y - a.y) * (x + .5 - x0) / (x1 - x0);
                        int v = (int) Math.round((box.maxY - height) * N / box.getYsize());
                        top[x] = Math.min(top[x], v);
                        bottom[x] = Math.max(bottom[x], v);
                    }
                    a = b;
                }
            }
            for (int x = N - 1; x >= 0; x--)
                next[x] = x + 1 < N && top[x] == top[x + 1] && bottom[x] == bottom[x + 1] ? next[x + 1] : x + 1;
        }

        void draw(GuiGraphics g, int cx, int cy, int w, int h, int color) {
            h = Math.clamp((int) Math.round(w * aspect), h / 2, h);
            int left = cx - w / 2, up = cy - h / 2;
            for (int i = 0; i < N; i = next[i]) {
                int x0 = left + i * w / N, x1 = left + next[i] * w / N;
                if (x1 > x0 && top[i] <= bottom[i])
                    g.fill(x0, up + top[i] * h / N, x1, up + (bottom[i] * h + N - 1) / N, color);
            }
            if (w >= 48 && color == WHITE) {
                int joint = left + (int) Math.round(w * seam);
                g.fill(joint - 1, up + 1, joint, up + h - 1, 0x90303c49);
                g.fill(left + 2, cy, joint - 3, cy + 1, 0x90303c49);
                if (h > 12) g.fill(left + 3, up + 2, left + 4, up + h - 2, 0x78303c49);
            }
        }
    }
}
