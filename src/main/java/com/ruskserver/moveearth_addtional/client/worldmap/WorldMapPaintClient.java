package com.ruskserver.moveearth_addtional.client.worldmap;

import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.*;

/** Per-connection drawing work survives closing the map while a save is in flight. */
public final class WorldMapPaintClient {
    private static ClientPacketListener connection;
    private static final Map<ResourceLocation, Session> SESSIONS = new HashMap<>();
    private WorldMapPaintClient() { }

    static Session session(ResourceLocation dimension) {
        tickConnection();
        return SESSIONS.computeIfAbsent(dimension, Session::new);
    }

    public static void tick() {
        tickConnection();
        SESSIONS.values().forEach(Session::tick);
    }

    private static void tickConnection() {
        var current = Minecraft.getInstance().getConnection();
        if (current != connection) {
            SESSIONS.clear();
            connection = current;
        }
    }

    public static void accept(Page page) {
        var session = SESSIONS.get(page.dimension());
        if (session != null) session.accept(page);
    }

    public static void result(Result result) {
        var session = SESSIONS.get(result.dimension());
        if (session != null) session.result(result);
    }

    enum Kind { DRAW, UNDO, REDO }
    record Change(List<Stroke> before, List<Stroke> after) {
        Change { before = List.copyOf(before); after = List.copyOf(after); }
        Change reverse() { return new Change(after, before); }
    }
    private record Save(UUID operation, Change change, Kind kind) { }

    static final class Session {
        final ResourceLocation dimension;
        final Map<UUID, Stroke> strokes = new LinkedHashMap<>();
        final ArrayDeque<Save> queue = new ArrayDeque<>();
        final ArrayDeque<Change> undo = new ArrayDeque<>();
        final ArrayDeque<Change> redo = new ArrayDeque<>();
        final List<Stroke> incoming = new ArrayList<>();
        UUID nation;
        boolean canShare;
        int ticks, serial, nextRequest;
        int sentAt, retries;
        Save sending;
        String error = "";
        long fingerprint = -1;

        Session(ResourceLocation dimension) { this.dimension = dimension; }

        boolean available() { return connection != null && connection.hasChannel(Edit.TYPE); }
        boolean busy() { return sending != null || !queue.isEmpty(); }
        boolean canUndo() { return !busy() && !undo.isEmpty(); }
        boolean canRedo() { return !busy() && !redo.isEmpty(); }

        boolean change(Change change) {
            if (!available() || queue.size() >= 64) {
                report("queue");
                return false;
            }
            queue.add(new Save(UUID.randomUUID(), change, Kind.DRAW));
            error = "";
            return true;
        }

        void undo() {
            if (canUndo()) queue.add(new Save(UUID.randomUUID(), undo.peekLast().reverse(), Kind.UNDO));
        }

        void redo() {
            if (canRedo()) queue.add(new Save(UUID.randomUUID(), redo.peekLast(), Kind.REDO));
        }

        List<Stroke> visible() {
            var view = new LinkedHashMap<>(strokes);
            if (sending != null) apply(view, sending.change);
            queue.forEach(save -> apply(view, save.change));
            return List.copyOf(view.values());
        }

        private static void apply(Map<UUID, Stroke> target, Change change) {
            change.before.forEach(stroke -> target.remove(stroke.id()));
            change.after.forEach(stroke -> target.put(stroke.id(), stroke));
        }

        void tick() {
            ticks++;
            if (!available()) return;
            if (sending == null && !queue.isEmpty()) {
                sending = queue.removeFirst();
                retries = 0;
                transmit();
            } else if (sending != null && ticks - sentAt >= 120) {
                if (++retries > 3) fail("timeout");
                else transmit();
            }
        }

        private void transmit() {
            serial++; // Replies to snapshots from before this edit are stale.
            incoming.clear();
            sentAt = ticks;
            PacketDistributor.sendToServer(new Edit(dimension, sending.operation,
                    sending.change.before, sending.change.after));
        }

        void refresh() {
            if (!available() || busy() || ticks < nextRequest) return;
            nextRequest = ticks + 40;
            incoming.clear();
            PacketDistributor.sendToServer(new Request(dimension, ++serial, fingerprint));
        }

        void accept(Page page) {
            if (page.serial() != serial || busy()) return;
            incoming.addAll(page.strokes());
            if (!page.last()) return;
            if (!Objects.equals(nation, page.nation())) {
                undo.clear();
                redo.clear();
            }
            fingerprint = page.fingerprint();
            nation = page.nation();
            canShare = page.canShare();
            strokes.clear();
            incoming.forEach(stroke -> strokes.put(stroke.id(), stroke));
            incoming.clear();
        }

        void result(Result result) {
            if (sending == null || !sending.operation.equals(result.operation())) return;
            if (result.error().equals("wait")) {
                sentAt = ticks - 110;
                return;
            }
            if (!result.error().isEmpty()) {
                fail(result.error());
                return;
            }
            apply(strokes, sending.change);
            switch (sending.kind) {
                case DRAW -> {
                    undo.add(sending.change);
                    if (undo.size() > 64) undo.removeFirst();
                    redo.clear();
                }
                case UNDO -> redo.add(undo.removeLast());
                case REDO -> undo.add(redo.removeLast());
            }
            sending = null;
            serial++;
            nextRequest = 0;
            fingerprint = -1;
            error = "";
        }

        private void fail(String reason) {
            sending = null;
            queue.clear();
            undo.clear();
            redo.clear();
            nextRequest = 0;
            fingerprint = -1;
            serial++;
            report(reason);
        }

        private void report(String reason) {
            error = reason;
            var player = Minecraft.getInstance().player;
            if (player != null) player.sendSystemMessage(MoveEarthMessage.warning(
                    Component.translatable("screen.moveearth_addtional.world_map.paint_error_" + reason)));
        }
    }

    static void renderStroke(GuiGraphics g, WorldMapViewport view, int width, int height, Stroke stroke) {
        int color = 0xFF000000 | stroke.color() & 0xFFFFFF;
        float thickness = (float) Math.max(1, stroke.width() * view.scale());
        var points = stroke.points();
        for (int i = 0; i < points.size(); i++) {
            var a = points.get(i == 0 ? 0 : i - 1);
            var b = points.get(i);
            int x = view.x(a.getX() + .5, width), y = view.z(a.getZ() + .5, height);
            int endX = view.x(b.getX() + .5, width), endY = view.z(b.getZ() + .5, height);
            float half = thickness / 2;
            if (Math.max(x, endX) + half < 0 || Math.min(x, endX) - half > width
                    || Math.max(y, endY) + half < 0 || Math.min(y, endY) - half > height) continue;
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2((double) endY - y, (double) endX - x)));
            g.pose().translate(0, -half, 0);
            g.pose().scale(1, thickness, 1);
            g.fill(0, 0, Math.max(1, (int) Math.hypot(endX - x, endY - y)), 1, color);
            g.pose().popPose();
            int radius = Math.max(1, (int) Math.ceil(half));
            g.fill(endX - radius, endY - radius, endX + radius, endY + radius, color);
        }
    }

    static boolean hit(Stroke stroke, WorldMapViewport view, int width, int height, double x, double y) {
        var points = stroke.points();
        double radius = Math.max(5, stroke.width() * view.scale() / 2 + 3);
        for (int i = 0; i < points.size(); i++) {
            var a = points.get(Math.max(0, i - 1));
            var b = points.get(i);
            double ax = view.x(a.getX() + .5, width), ay = view.z(a.getZ() + .5, height);
            double bx = view.x(b.getX() + .5, width), by = view.z(b.getZ() + .5, height);
            double dx = bx - ax, dy = by - ay;
            double squared = dx * dx + dy * dy;
            double t = squared == 0 ? 0 : Math.clamp(((x - ax) * dx + (y - ay) * dy) / squared, 0, 1);
            if (Math.hypot(x - ax - t * dx, y - ay - t * dy) <= radius) return true;
        }
        return false;
    }
}
