package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.s2.siege.IslandWarPackets;
import com.ruskserver.moveearth_addtional.s2.siege.IslandWarService.Action;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;
import java.util.UUID;

public final class IslandWarScreen extends Screen implements SuppressesChatOverlay {
    private static final UUID NONE = new UUID(0, 0);
    private static final int TEXT = 0xffe7edf5, MUTED = 0xffa3b2c5, ACCENT = 0xff7ac7ff, GOLD = 0xffefbd77;
    private static int sequence;

    static int nextRequest() { return ++sequence; }

    private final Screen parent;
    private final ResourceLocation dimension;
    private final ChunkPos chunk;
    private CompoundTag view;
    private String error = "";
    private Action confirmation;
    private int request;
    private int waiting;
    private boolean loaded;

    public IslandWarScreen(Screen parent, ResourceLocation dimension, ChunkPos chunk) {
        super(label("title"));
        this.parent = parent;
        this.dimension = dimension;
        this.chunk = chunk;
    }

    public static boolean available(Minecraft game) {
        return game.getConnection() != null && game.getConnection().hasChannel(IslandWarPackets.Request.TYPE);
    }

    public static void receive(IslandWarPackets.View packet) {
        if (Minecraft.getInstance().screen instanceof S2HubScreen hub) {
            hub.acceptIslandWar(packet);
        } else if (Minecraft.getInstance().screen instanceof IslandWarScreen screen && screen.request == packet.id()) {
            screen.waiting = 0;
            String result = packet.data().getString("Result");
            if (result.equals("quote")) {
                screen.view = packet.data();
                screen.error = "";
            } else if (result.equals("overview")) {
                S2HubScreen.requestTab(com.ruskserver.moveearth_addtional.s2.S2HubTab.SIEGE);
            } else screen.error = result;
        }
    }

    @Override protected void init() {
        if (!loaded) {
            loaded = true;
            refresh();
        }
    }

    @Override public void tick() {
        if (waiting > 0 && --waiting == 0) {
            request = 0;
            error = "timeout";
        }
    }

    private void refresh() {
        send(Action.QUOTE, NONE, 0);
    }

    private void send(Action action, UUID target, long price) {
        if (!available(minecraft)) { error = "disabled"; return; }
        request = nextRequest();
        waiting = 100;
        error = "";
        PacketDistributor.sendToServer(new IslandWarPackets.Request(request, action, dimension,
                chunk, target, price));
    }

    private Rect panel() {
        int w = Math.min(332, width - 16);
        int h = Math.min(200, height - 12);
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }

    private Rect button(Rect panel, int slot) {
        int width = (panel.width() - 32) / 3;
        return new Rect(panel.x() + 10 + slot * (width + 6), panel.bottom() - 30, width, 20);
    }

    private Rect refreshButton(Rect p) {
        return new Rect(p.right() - 62, p.y() + 6, 52, 18);
    }

    private String reason(Action action) {
        if (waiting > 0 || !error.isEmpty()) return "refresh";
        if (view == null) return "loading";
        return switch (action) {
            case CLAIM -> view.getString("ClaimReason");
            case NOTICE -> view.getString("NoticeReason");
            default -> "";
        };
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        MoveEarthUi.drawBackground(g, width, height);
        Rect p = panel();
        MoveEarthUi.drawPanel(g, p);
        line(g, p, 12, getTitle(), TEXT);
        if (confirmation == null && view != null && waiting == 0 && error.isEmpty()) {
            Rect refresh = refreshButton(p);
            MoveEarthUi.drawButton(g, font, refresh, label("refresh"), ACCENT, refresh.contains(mx, my), true);
        }
        if (confirmation != null) {
            line(g, p, 39, actionLabel(confirmation), GOLD);
            line(g, p, 58, label("target", view.getString("Opponent"), view.getInt("Island")), TEXT);
            if (confirmation == Action.CLAIM) line(g, p, 76, label("claim_price", view.getInt("ClaimCost")), MUTED);
            if (confirmation == Action.NOTICE) {
                line(g, p, 76, label("guarantee", view.getLong("Guarantee")), GOLD);
                line(g, p, 91, label("forfeit_warning"), MUTED);
            }
            draw(g, p, 0, Component.translatable("gui.cancel"), mx, my, true);
            draw(g, p, 2, actionLabel(confirmation), mx, my, true);
            return;
        }
        if (view != null) {
            line(g, p, 36, label("target", view.getString("Opponent"), view.getInt("Island")), TEXT);
            line(g, p, 52, label("area", view.getInt("Chunks")), MUTED);
            line(g, p, 72, label("influence", view.getInt("Influence")), ACCENT);
            line(g, p, 88, view.getLong("ClaimLeft") > 0 ? label("claim_left", view.getLong("ClaimLeft"))
                    : label("claim_price", view.getInt("ClaimCost")), TEXT);
            line(g, p, 104, label("guarantee", view.getLong("Guarantee")), GOLD);
            draw(g, p, 1, actionLabel(Action.CLAIM), mx, my, reason(Action.CLAIM).isEmpty());
            draw(g, p, 2, actionLabel(Action.NOTICE), mx, my, reason(Action.NOTICE).isEmpty());
            String why = button(p, 1).contains(mx, my) ? reason(Action.CLAIM) : reason(Action.NOTICE);
            if (waiting == 0 && error.isEmpty() && !why.isEmpty()) line(g, p, 124, label(why), MUTED);
        }
        if (waiting > 0 || !error.isEmpty()) line(g, p, 136, label(waiting > 0 ? "loading" : error), GOLD);
        draw(g, p, 0, label("back"), mx, my, true);
        if (waiting == 0 && (view == null || !error.isEmpty())) draw(g, p, 2, label("refresh"), mx, my, true);
    }

    private void line(GuiGraphics g, Rect p, int offset, Component text, int color) {
        int max = p.width() - 24;
        if (p.y() + offset + 10 >= p.bottom() - 30) return;
        if (font.width(text) > max) {
            g.drawString(font, font.plainSubstrByWidth(text.getString(), max - font.width("…")) + "…", p.x() + 12, p.y() + offset, color, false);
        } else g.drawString(font, text, p.x() + 12, p.y() + offset, color, false);
    }

    private void draw(GuiGraphics g, Rect p, int slot, Component text, int mx, int my, boolean enabled) {
        Rect r = button(p, slot);
        MoveEarthUi.drawButton(g, font, r, text, ACCENT, r.contains(mx, my), enabled);
    }

    @Override public boolean mouseClicked(double mx, double my, int mouseButton) {
        if (mouseButton != 0) return false;
        Rect p = panel();
        if (confirmation != null) {
            if (button(p, 0).contains(mx, my)) confirmation = null;
            else if (button(p, 2).contains(mx, my)) {
                Action action = confirmation;
                confirmation = null;
                send(action, view.getUUID("QuoteKey"),
                        action == Action.CLAIM ? view.getInt("ClaimCost") : view.getLong("Guarantee"));
            }
            return true;
        }
        if (view != null && waiting == 0 && error.isEmpty() && refreshButton(p).contains(mx, my)) {
            refresh();
            return true;
        }
        if (button(p, 0).contains(mx, my)) {
            onClose();
            return true;
        }
        if (waiting == 0 && button(p, 2).contains(mx, my) && (view == null || !error.isEmpty())) {
            refresh();
            return true;
        }
        if (view == null) return false;
        if (button(p, 1).contains(mx, my)) {
            if (reason(Action.CLAIM).isEmpty()) confirmation = Action.CLAIM;
            return true;
        }
        if (button(p, 2).contains(mx, my)) {
            if (reason(Action.NOTICE).isEmpty()) confirmation = Action.NOTICE;
            return true;
        }
        return false;
    }

    @Override public void onClose() {
        if (confirmation != null) confirmation = null;
        else minecraft.setScreen(parent);
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}
    @Override public boolean isPauseScreen() { return false; }

    private static Component actionLabel(Action action) { return label("action_" + action.name().toLowerCase(Locale.ROOT)); }
    public static Component label(String key, Object... args) {
        return Component.translatable("screen.moveearth_addtional.island_war." + key, args);
    }
}
