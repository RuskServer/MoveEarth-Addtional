package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapClient;
import com.ruskserver.moveearth_addtional.s2.siege.IslandWarPackets;
import com.ruskserver.moveearth_addtional.s2.siege.IslandWarService.Action;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.client.IslandWarScreen.label;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class IslandWarHubView {
    private static final UUID NONE = new UUID(0L, 0L);
    private static final DateTimeFormatter JST = DateTimeFormatter.ofPattern("MM/dd HH:mm 'JST'", Locale.ROOT)
            .withZone(ZoneId.of("Asia/Tokyo"));

    private CompoundTag view;
    private CompoundTag confirmation;
    private String error = "";
    private int request;
    private int wait;
    private int refresh;

    void tick(Minecraft game, boolean visible) {
        if (wait > 0 && --wait == 0) {
            request = 0;
            error = "timeout";
            refresh = 100;
        }
        if (!visible || hasModal() || wait > 0) return;
        if (refresh > 0) refresh--;
        else send(game, Action.LIST, NONE);
    }

    void entered() { refresh = 0; }

    void accept(IslandWarPackets.View reply) {
        if (request == 0 || request != reply.id()) return;
        wait = 0;
        request = 0;
        refresh = 100;
        String result = reply.data().getString("Result");
        if ("overview".equals(result)) {
            view = reply.data();
            error = "";
        } else error = result;
    }

    private void send(Minecraft game, Action action, UUID id) {
        if (game.level == null || !IslandWarScreen.available(game)) return;
        request = IslandWarScreen.nextRequest();
        wait = 100;
        error = "";
        PacketDistributor.sendToServer(new IslandWarPackets.Request(request, action,
                game.level.dimension().location(), new ChunkPos(0, 0), id, 0));
    }

    private CompoundTag war() {
        if (view == null) return new CompoundTag();
        var rows = view.getList("Wars", Tag.TAG_COMPOUND);
        return rows.isEmpty() ? new CompoundTag() : rows.getCompound(0);
    }

    private String refusal(CompoundTag war) {
        if (!war.hasUUID("Id")) return "no_wars";
        if (wait > 0) return "loading";
        return !error.isEmpty() ? error : war.getString("StartReason");
    }

    static Rect card(Rect content) {
        return new Rect(content.x(), content.y(), content.width(), Math.min(content.height(), 112));
    }

    private boolean canChooseIsland(CompoundTag war) {
        return view != null && error.isEmpty() && !war.hasUUID("Id");
    }

    private static Rect mapButton(Rect r) {
        int w = Math.min(106, (r.width() - 30) / 2);
        return new Rect(r.x() + 10, r.bottom() - 27, w, 19);
    }

    private static Rect startButton(Rect r) {
        int w = Math.min(104, (r.width() - 30) / 2);
        return new Rect(r.right() - w - 10, r.bottom() - 27, w, 19);
    }

    void render(GuiGraphics g, Font font, Rect content, int mx, int my) {
        Rect r = card(content);
        drawCard(g, r, ACCENT, false, false);
        line(g, font, r, 8, label("title"), TEXT);
        var war = war();
        if (view != null) {
            Component influence = label("influence", view.getInt("Influence"));
            int x = r.right() - font.width(influence) - 10;
            if (x > r.x() + font.width(label("title")) + 25) {
                g.drawString(font, influence, x, r.y() + 8, MUTED, false);
            }
        }
        if (war.hasUUID("Id")) {
            line(g, font, r, 25, target(war), TEXT);
            line(g, font, r, 39, label("stage_" + war.getString("Stage").toLowerCase(Locale.ROOT)), GOLD);
            if (war.getLong("BattleEnd") > 0) {
                line(g, font, r, 53, label("battle_ends", war.getInt("BattleDay"),
                        JST.format(Instant.ofEpochMilli(war.getLong("BattleEnd")))), MUTED);
            } else if ("INTERMISSION".equals(war.getString("Stage"))) {
                line(g, font, r, 53, label("battle_resume"), MUTED);
            } else if (war.getLong("Wait") > 0) line(g, font, r, 53, label("waiting_days", war.getLong("Wait")), MUTED);
            else if (war.getLong("StartAt") > 0)
                line(g, font, r, 53, label("starts_at", JST.format(Instant.ofEpochMilli(war.getLong("StartAt")))), MUTED);
            else if (refusal(war).isEmpty()) line(g, font, r, 53, label("start_hours"), MUTED);
            line(g, font, r, 67, label("guarantee", war.getLong("Guarantee")), MUTED);
            if (war.getInt("RequiredFlags") > 0) {
                line(g, font, r, 81, label("battle_flags", war.getInt("HeldFlags"), war.getInt("RequiredFlags")), TEXT);
            }
        } else {
            line(g, font, r, 27, label(error.isEmpty() ? view == null ? "loading" : "no_wars" : error), MUTED);
            if (view != null && error.isEmpty()) line(g, font, r, 45, label("map_hint"), MUTED);
        }
        if (war.hasUUID("Id") && !error.isEmpty()) line(g, font, r, 53, label(error), DANGER);
        Rect map = mapButton(r);
        Rect start = startButton(r);
        if (canChooseIsland(war)) {
            drawButton(g, font, map, label("map"), ACCENT, map.contains(mx, my), true);
        }
        if ("READY".equals(war.getString("Stage")) && war.getBoolean("Outgoing")) {
            String reason = refusal(war);
            drawButton(g, font, start, label("action_start"), GOLD, start.contains(mx, my), reason.isEmpty());
            if (!reason.isEmpty() && !hasModal() && start.contains(mx, my))
                g.renderTooltip(font, label(reason), mx, my);
        }
    }

    boolean click(Minecraft game, S2HubScreen parent, Rect content, double mx, double my) {
        Rect r = card(content);
        if (!r.contains(mx, my)) return false;
        var war = war();
        if (canChooseIsland(war) && mapButton(r).contains(mx, my)) {
            WorldMapClient.openClaims(game, parent);
            return true;
        }
        if ("READY".equals(war.getString("Stage")) && startButton(r).contains(mx, my)
                && war.getBoolean("Outgoing") && refusal(war).isEmpty()) {
            confirmation = war.copy();
        }
        return true;
    }

    boolean hasModal() { return confirmation != null; }

    void cancel() { confirmation = null; }

    private static Rect modal(Rect content) {
        int w = Math.min(content.width(), 334);
        return new Rect(content.x() + (content.width() - w) / 2,
                content.y() + Math.max(0, (content.height() - 120) / 2), w, 120);
    }

    private static Rect confirmButton(Rect r, boolean confirm) {
        return new Rect(confirm ? r.right() - 108 : r.x() + 12, r.bottom() - 29, 96, 20);
    }

    void renderModal(GuiGraphics g, Font font, Rect content, int width, int height, int mx, int my) {
        if (confirmation == null) return;
        Rect r = modal(content);
        drawModalBackdrop(g, width, height);
        drawPanel(g, r);
        line(g, font, r, 11, label("action_start"), GOLD);
        line(g, font, r, 29, target(confirmation), TEXT);
        line(g, font, r, 44, label("guarantee", confirmation.getLong("Guarantee")), MUTED);
        g.drawWordWrap(font, label("start_warning"), r.x() + 10, r.y() + 59, r.width() - 20, TEXT);
        Rect cancel = confirmButton(r, false);
        Rect start = confirmButton(r, true);
        drawButton(g, font, cancel, Component.translatable("gui.cancel"), MUTED, cancel.contains(mx, my), true);
        drawButton(g, font, start, label("action_start"), GOLD, start.contains(mx, my), true);
    }

    boolean clickModal(Minecraft game, Rect content, double mx, double my, int button) {
        if (confirmation == null) return false;
        if (button == 0) {
            Rect r = modal(content);
            if (confirmButton(r, false).contains(mx, my)) cancel();
            else if (confirmButton(r, true).contains(mx, my)) {
                UUID id = confirmation.getUUID("Id");
                cancel();
                send(game, Action.START, id);
            }
        }
        return true;
    }

    private static Component target(CompoundTag war) {
        return label(war.getBoolean("Outgoing") ? "outgoing_target" : "incoming_target",
                war.getString("Opponent"), war.getInt("Island"));
    }

    private static void line(GuiGraphics g, Font font, Rect r, int y, Component text, int color) {
        if (y + 9 >= r.height()) return;
        int w = r.width() - 20;
        if (font.width(text) > w) {
            g.drawString(font, font.plainSubstrByWidth(text.getString(), Math.max(0, w - font.width("…"))) + "…",
                    r.x() + 10, r.y() + y, color, false);
        } else g.drawString(font, text, r.x() + 10, r.y() + y, color, false);
    }
}
