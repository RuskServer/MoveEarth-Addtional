package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.s2.siege.BattleHud;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public final class SiegeHud {
    private static final String KEY = "screen.moveearth_addtional.island_war.hud.";
    private static BattleHud current, previous;
    private static long received;
    private static ClientLevel world;

    private SiegeHud() {}

    public static void receive(BattleHud data) {
        if (data.goal() == BattleHud.Goal.CLEAR) {
            if (current != null && current.war().equals(data.war())) reset();
            return;
        }
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(data.dimension())) return;
        previous = level == world && current != null && current.war().equals(data.war()) ? current : null;
        current = data;
        world = level;
        received = Util.getMillis();
    }

    public static void reset() {
        current = previous = null;
        world = null;
    }

    private static String clock(int seconds) {
        return (seconds / 60) + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    static int draw(GuiGraphics g, Minecraft mc, boolean flying) {
        int y = flying ? 26 : 7;
        long age = Util.getMillis() - received;
        if (current == null || world != mc.level || age >= 5000) {
            reset();
            return y;
        }
        var data = current;
        boolean bright = world.isDay() && mc.gameRenderer.getMainCamera().getLookVector().y() > -.35;
        int ink = bright ? 0xff132d48 : 0xfff0f7ff;
        int blue = bright ? 0xff176492 : 0xff63ceff;
        int red = bright ? 0xff932c40 : 0xffff717a;
        int amber = bright ? 0xff94500b : 0xffffc251;
        int side = data.attacking() ? blue : red;
        String key = KEY + (data.attacking() ? "attack." : "defend.") + data.goal().name().toLowerCase(Locale.ROOT);
        String goal = Component.translatable(key, data.goal() == BattleHud.Goal.OCCUPY
                ? clock(data.value()) : Integer.toString(data.value())).getString();
        int elapsed = (int) (age / 1000);
        if (data.collapse() > 0) goal += "  " + Component.translatable(KEY + "collapse",
                clock(Math.max(0, data.collapse() - elapsed))).getString();
        String timer = clock(Math.max(0, data.seconds() - elapsed));
        int center = g.guiWidth() / 2, width = Math.clamp(g.guiWidth() * 2 / 5, 156, 272);
        var font = mc.font;
        int tw = font.width(timer);
        goal = font.plainSubstrByWidth(goal, g.guiWidth() - tw - 32);
        int gw = font.width(goal), x = center - (gw + 13 + tw) / 2;
        boolean paused = data.goal() == BattleHud.Goal.CONTESTED;
        g.drawString(font, goal, x, y, paused ? amber : ink, false);
        g.fill(x + gw + 6, y, x + gw + 7, y + 8, ink);
        g.drawString(font, timer, x + gw + 13, y, ink, false);
        int left = center - width / 2, bar = y + 13;
        g.fill(left, bar, left + width, bar + 2, bright ? 0xbb829aba : 0x99677888);
        if (data.progress() > 0) {
            int edge = left + Math.round(width * data.progress());
            g.fill(left, bar, edge, bar + 2, paused ? amber : side);
            g.fill(edge - 1, bar - 1, edge, bar + 3, paused ? amber : side);
        }
        int count = data.points().size();
        for (int i = 0; i < count; i++) {
            var point = data.points().get(i);
            int mid = center + (2 * i + 1 - count) * Math.min(width / 4, 56) / 2;
            int top = bar + 6;
            boolean friendly = point.attacker() == data.attacking();
            int owner = friendly ? blue : red;
            float progress = point.fraction();
            if (!point.contested() && previous != null && previous.points().size() == count) {
                var old = previous.points().get(i);
                if (old.attacker() == point.attacker() && old.fraction() < progress) {
                    progress = old.fraction() + (progress - old.fraction()) * Math.min(1f, age / 900f);
                }
            }
            int color = point.contested() ? amber : owner;
            g.renderOutline(mid - 8, top, 17, 17, color);
            if (progress > 0) perimeter(g, mid, top, Math.round(progress * 64),
                    point.contested() ? (bright ? 0xffdf8b21 : 0xffffedab) : friendly ? red : blue);
            String letter = Character.toString('A' + i);
            g.drawString(font, letter, mid - font.width(letter) / 2 + 1, top + 5, color, false);
        }
        return bar + (count == 0 ? 5 : 26);
    }

    // Clockwise, starting at twelve o'clock. Each corner belongs to exactly one edge.
    private static void perimeter(GuiGraphics g, int x, int y, int n, int color) {
        if (n > 0) g.fill(x, y, x + Math.min(n, 8), y + 1, color);
        if (n > 8) g.fill(x + 8, y, x + 9, y + Math.min(n - 8, 16), color);
        if (n > 24) g.fill(x + 9 - Math.min(n - 24, 16), y + 16, x + 9, y + 17, color);
        if (n > 40) g.fill(x - 8, y + 17 - Math.min(n - 40, 16), x - 7, y + 17, color);
        if (n > 56) g.fill(x - 8, y, x - 8 + n - 56, y + 1, color);
    }
}
