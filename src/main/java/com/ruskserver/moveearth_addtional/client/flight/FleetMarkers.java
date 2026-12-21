package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.flight.FleetContacts;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.*;

final class FleetMarkers {
    private record Track(FleetContacts.Contact contact, Vec3 velocity) {}
    private record Label(int x, int y, int w) {}
    private static final Map<UUID, Track> tracks = new LinkedHashMap<>();
    private static long received;
    private static int seatId;

    static void clear() {
        if (!tracks.isEmpty()) tracks.clear();
        seatId = -1;
    }

    static void accept(FleetContacts packet) {
        long now = Util.getMillis();
        if (seatId != packet.seat() || now - received > 800) clear();
        seatId = packet.seat();
        var next = new LinkedHashMap<UUID, Track>();
        for (var c : packet.contacts()) {
            var old = tracks.get(c.hull());
            var delta = old == null ? Vec3.ZERO : c.center().subtract(old.contact.center());
            next.put(c.hull(), new Track(c, delta.lengthSqr() > 24 * 24 ? Vec3.ZERO : delta));
        }
        tracks.clear();
        tracks.putAll(next);
        received = now;
    }

    static void draw(GuiGraphics g, Font font, Camera camera, Vec3 pilot, int seat, int top) {
        long age = Util.getMillis() - received;
        if (seatId != seat || tracks.isEmpty() || age > 800) return;
        boolean carriers = seat == FleetContacts.CARRIERS;
        int w = g.guiWidth(), h = g.guiHeight();
        double scale = h * .5 / Math.tan(Math.toRadians(FlightCamera.fieldOfView()) * .5);
        var forward = new Vec3(camera.getLookVector());
        var left = new Vec3(camera.getLeftVector());
        var up = new Vec3(camera.getUpVector());
        var labels = new ArrayList<Label>();
        for (var track : tracks.values()) {
            var c = track.contact;
            var center = c.center().add(track.velocity.scale(Math.min(1, age / 200.0)));
            var offset = center.subtract(camera.getPosition());
            double depth = offset.dot(forward);
            if (depth <= .1) continue;
            double distance = center.distanceTo(pilot);
            // Range is decided at the server sample, before motion prediction.
            int x = (int) Math.round(w * .5 - offset.dot(left) * scale / depth);
            int y = (int) Math.round(h * .5 - offset.dot(up) * scale / depth);
            int r = Math.clamp((int) Math.round(scale * 3.5 / depth), 7, 19);
            if (x < r || x >= w - r || y < r || y >= h - r) continue;
            int color = switch (c.side()) {
                case OWN -> MoveEarthUi.ACCENT;
                case ALLY -> MoveEarthUi.SUCCESS;
                case HOSTILE -> MoveEarthUi.DANGER;
                case NEUTRAL -> MoveEarthUi.MUTED;
            };
            for (int sx : new int[]{-1, 1}) for (int sy : new int[]{-1, 1}) {
                int a = x + sx * r, b = y + sy * r, len = (r + 1) / 2;
                int l = Math.min(a, a - sx * len), t = Math.min(b, b - sy * len);
                g.fill(l - 1, b - 1, l + len + 2, b + 2, 0xa00b1620);
                g.fill(a - 1, t - 1, a + 2, t + len + 2, 0xa00b1620);
                g.fill(l, b, l + len + 1, b + 1, color);
                g.fill(a, t, a + 1, t + len + 1, color);
            }
            String name = carriers || c.name().isBlank() ? Component.translatable("flight.moveearth_addtional.hud."
                    + (carriers ? "carrier_" : "contact_")
                    + c.side().name().toLowerCase(Locale.ROOT)).getString() : font.plainSubstrByWidth(c.name(), 58);
            String label = name + "  " + Math.round(distance) + "m";
            int width = font.width(label);
            int lx = Math.clamp(x - width / 2, 2, w - width - 2);
            int ly = y - r - 12;
            if (ly < top) ly = Math.max(top, y + r + 4);
            // The speed and altitude tapes are fixed, but the bracket must stay on the hull.
            if (!carriers && Math.abs(Math.abs(x - w / 2) - Math.clamp(w / 5, 51, 119)) < 36 + width / 2
                    && ly >= h / 2 - 35 && ly < h / 2 + 43) {
                ly = y < h / 2 ? Math.max(top, h / 2 - 38) : h / 2 + 45;
            }
            if (ly + 10 >= h) continue;
            boolean occupied = false;
            for (var taken : labels) {
                if (Math.abs(ly - taken.y) < 11 && lx < taken.x + taken.w + 3 && lx + width + 3 > taken.x) {
                    occupied = true;
                    break;
                }
            }
            if (!occupied) {
                labels.add(new Label(lx, ly, width));
                g.drawString(font, label, lx, ly, color, true);
            }
        }
    }
}
