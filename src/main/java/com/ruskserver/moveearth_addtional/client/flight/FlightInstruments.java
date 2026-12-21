package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.flight.FlightAtmosphere;
import com.ruskserver.moveearth_addtional.flight.FlightPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class FlightInstruments {
    private static final int[] WARNINGS = {8, 1, 2, 16, 4};
    private static final String[] DIRECTIONS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    private FlightInstruments() {}

    static void waiting(GuiGraphics graphics, Font font, Component dismount) {
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 50;
        centeredLines(graphics, font, text("waiting"), x, y, graphics.guiWidth() - 12, MoveEarthUi.GOLD);
        centeredLines(graphics, font, text("leave", dismount), x, y + 17, graphics.guiWidth() - 12, MoveEarthUi.TEXT);
    }

    static int draw(GuiGraphics graphics, Minecraft game, FlightPackets.Telemetry data, FlightPackets.WeaponStatus weapon,
                    boolean details, boolean freeLook, int top, Component lookKey, Component detailsKey, Component dismountKey) {
        var font = game.font;
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        int center = width / 2;
        int y = height / 2;
        int separation = Math.clamp(width / 5, 51, 119);
        compass(graphics, font, data, center, Math.min(width - 24, 192));
        if (freeLook) centeredText(graphics, font, text("free_look"), center, top, MoveEarthUi.ACCENT);
        boolean plane = (data.settings() & 1) != 0;
        int warningY = top + (freeLook ? 12 : 0);
        if (plane) {
            centeredText(graphics, font, text("air_data", data.throttle(), Math.round(data.incidence())),
                    center, warningY, MoveEarthUi.ACCENT);
            warningY += 12;
            if (data.stall()) {
                centeredText(graphics, font, text("stall"), center, warningY, MoveEarthUi.DANGER);
                warningY += 12;
            }
        }
        warnings(graphics, font, data, center, warningY, width - 16);

        flightGauge(graphics, font, center - separation, y, false, plane ? "airspeed" : "speed",
                Component.literal(number(data.speed(), false)), text("speed_unit"), data.speed(), 4);
        if (FlightHud.cruise) centeredText(graphics, font, text("cruise_active"),
                center - separation, y + 25, MoveEarthUi.ACCENT);
        flightGauge(graphics, font, center + separation, y, true, "altitude",
                Component.literal(Integer.toString(Math.round(data.altitude()))),
                text("altitude_rate", number(data.climb(), true)),
                data.altitude(), 20);
        var band = text("band." + FlightAtmosphere.band(data.altitude()));
        var atmosphere = text("atmosphere", band, Math.round(100 * FlightAtmosphere.density(data.altitude())));
        centeredText(graphics, font, atmosphere, center + separation, y + 32, MoveEarthUi.ACCENT);

        int foot = height - 7;
        var controls = text("controls", lookKey, detailsKey, dismountKey);
        var hint = (plane ? text("air_controls", game.options.keyUp.getTranslatedKeyMessage(), game.options.keyDown.getTranslatedKeyMessage(), game.options.keyJump.getTranslatedKeyMessage()) : text("cruise", FlightHud.CRUISE.getTranslatedKeyMessage())).copy().append("   ").append(controls);
        if (font.width(hint) <= width - 26) controls = hint;
        if (font.width(controls) + 12 > width - 14) controls = text("leave", dismountKey);
        centeredLines(graphics, font, controls, center, foot - 15, width - 14, MoveEarthUi.MUTED);

        int cornerWidth = Math.min(138, (width - 24) / 2);
        int bottom = foot - 20;
        int systemsTop = systems(graphics, font, data, 10, bottom, cornerWidth);
        armament(graphics, font, weapon, width - 10, bottom);
        if (game.player.getAirSupply() < game.player.getMaxAirSupply() / 4) {
            int air = Math.max(0, Math.round(100F * game.player.getAirSupply() / game.player.getMaxAirSupply()));
            centeredText(graphics, font, text("air", air), center, y + 36, MoveEarthUi.GOLD);
        }
        if (details) details(graphics, font, data, width, height);
        // Vanilla unfocused chat ends at height - 40. Keep its last line above the left instruments.
        return Math.max(0, height - 40 - systemsTop + 3);
    }

    private static void armament(GuiGraphics graphics, Font font, FlightPackets.WeaponStatus weapon,
                                 int right, int bottom) {
        if (weapon == null || weapon.groups().isEmpty()) {
            rightText(graphics, font, text("armament_empty"), right, bottom - 10, MoveEarthUi.MUTED);
            return;
        }
        FlightHud.RACK.draw(graphics, font, weapon, right, bottom, FlightHud.CYCLE.getTranslatedKeyMessage());
    }

    private static void rightText(GuiGraphics graphics, Font font, Component line, int right, int y, int color) {
        graphics.drawString(font, line, right - font.width(line), y, color, true);
    }

    private static void compass(GuiGraphics graphics, Font font, FlightPackets.Telemetry data, int center, int width) {
        int bearing = Math.floorMod(Math.round(data.heading()) + 180, 360);
        int nearest = Math.floorDiv(bearing + 22, 45) % DIRECTIONS.length;
        var heading = text("heading", text("direction_" + DIRECTIONS[nearest]), bearing);
        centeredText(graphics, font, heading, center, 2, MoveEarthUi.TEXT);
        int first = Math.floorDiv(bearing - 49, 5) * 5;
        for (int angle = first; angle <= bearing + 49; angle += 5) {
            int x = center + Math.round((angle - bearing) * width / 100F);
            if (Math.abs(x - center) < 4) continue;
            int length = angle % 15 == 0 ? 5 : 3;
            tick(graphics, x, 20 - length, 1, length, MoveEarthUi.TEXT);
        }
        tick(graphics, center, 13, 1, 8, MoveEarthUi.GOLD);
    }

    private static void flightGauge(GuiGraphics graphics, Font font, int center, int y, boolean right,
                                    String label, Component value, Component rate, float reading, int spacing) {
        int tape = center + (right ? -32 : 32);
        int first = Math.floorDiv((int) Math.floor(reading), spacing) * spacing;
        for (int i = -3; i <= 4; i++) {
            int valueAt = first + i * spacing;
            if (!right && valueAt < 0) continue;
            int lineY = y + Math.round((reading - valueAt) / spacing * 9);
            int delta = Math.abs(lineY - y);
            if (delta < 5 || delta > 30) continue;
            int length = Math.floorMod(valueAt, spacing * 2) == 0 ? 5 : 3;
            tick(graphics, right ? tape : tape - length + 1, lineY, length, 1, MoveEarthUi.MUTED);
        }
        int marker = right ? tape - 2 : tape - 4;
        tick(graphics, marker, y, 7, 1, MoveEarthUi.ACCENT);
        int scale = font.width(value) <= 27 ? 2 : 1;
        graphics.pose().pushPose();
        graphics.pose().translate(center, y - 4 * scale, 0);
        graphics.pose().scale(scale, scale, 1);
        centeredText(graphics, font, value, 0, 0, MoveEarthUi.TEXT);
        graphics.pose().popPose();
        centeredText(graphics, font, text(label), center, y - 20, MoveEarthUi.MUTED);
        centeredText(graphics, font, rate, center, y + 12, MoveEarthUi.MUTED);
    }

    private static void centeredText(GuiGraphics graphics, Font font, Component label, int center, int y, int color) {
        graphics.drawString(font, label, center - font.width(label) / 2, y, color, true);
    }

    private static void tick(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x + 1, y + 1, x + width + 1, y + height + 1, 0xb018202d);
        graphics.fill(x, y, x + width, y + height, color);
    }

    private static int systems(GuiGraphics graphics, Font font, FlightPackets.Telemetry data, int x, int bottom, int width) {
        int fuel = Math.clamp(data.fuel(), 0, 100);
        int power = Math.clamp(Math.round(data.output() * 100), 0, 100);
        int fuelColor = fuel <= 10 ? MoveEarthUi.DANGER : fuel <= 25 ? MoveEarthUi.GOLD : MoveEarthUi.ACCENT;
        var booster = booster(data);
        var boosterLines = booster == null ? List.<FormattedCharSequence>of() : font.split(booster, width);
        int top = bottom - 32 - (boosterLines.isEmpty() ? 0 : 4 + boosterLines.size() * 10);
        gaugeRow(graphics, font, x, top, width, "fuel", fuel, fuelColor);
        gaugeRow(graphics, font, x, top + 16, width, "thrust", power, MoveEarthUi.ACCENT);
        int lineY = top + 36;
        int color = data.boostersBurning() > 0 ? MoveEarthUi.GOLD : MoveEarthUi.MUTED;
        for (var line : boosterLines) {
            graphics.drawString(font, line, x, lineY, color, true);
            lineY += 10;
        }
        return top;
    }

    private static void gaugeRow(GuiGraphics graphics, Font font, int x, int y, int width,
                                 String label, int value, int color) {
        var amount = text("percent", value);
        graphics.drawString(font, text(label), x, y, MoveEarthUi.TEXT, true);
        graphics.drawString(font, amount, x + width - font.width(amount), y, color, true);
        graphics.fill(x, y + 11, x + width, y + 13, 0x5518202d);
        if (value > 0) graphics.fill(x, y + 11, x + Math.max(1, width * value / 100), y + 13, color);
    }

    private static void warnings(GuiGraphics graphics, Font font, FlightPackets.Telemetry data,
                                 int center, int y, int width) {
        for (int flag : WARNINGS) {
            if ((data.warnings() & flag) == 0) continue;
            var warning = Component.translatable("flight.moveearth_addtional.warning_" + flag);
            y += centeredLines(graphics, font, warning, center, y, width, flag == 8 ? MoveEarthUi.DANGER : MoveEarthUi.GOLD) + 2;
        }
    }

    private static Component booster(FlightPackets.Telemetry data) {
        if (data.boostersReady() + data.boostersBurning() + data.boostersUnavailable() == 0) return null;
        if (data.boostersBurning() > 0)
            return text("boost_firing", data.boostersBurning(), number(data.boosterTicks() / 20F, false));
        if (data.boostersReady() > 0) return text("boost_ready",data.boostersReady());
        return text(data.boosterTicks() > 0 ? "boost_locked" : "boost_empty");
    }

    private static void details(GuiGraphics graphics, Font font, FlightPackets.Telemetry data, int screenWidth, int screenHeight) {
        var lines = List.of(
                Component.translatable("flight.moveearth_addtional.engines", data.engines(), data.blocked()),
                Component.translatable((data.settings() & 1) != 0 ? "flight.moveearth_addtional.hud.wing_lift" : "flight.moveearth_addtional.lift", Math.round(data.lift() * 100)),
                Component.translatable("flight.moveearth_addtional.bank", Math.round(data.bank()), Math.round(data.targetBank())),
                (data.settings() & 1) != 0 ? text("air_controls", Minecraft.getInstance().options.keyUp.getTranslatedKeyMessage(), Minecraft.getInstance().options.keyDown.getTranslatedKeyMessage(), Minecraft.getInstance().options.keyJump.getTranslatedKeyMessage()) : Component.translatable("flight.moveearth_addtional.axes", axis(data, 32), axis(data, 64), axis(data, 128)));
        int width = Math.min(screenWidth - 16, font.width(lines.getLast()) + 16);
        for (var line : lines) width = Math.min(screenWidth - 16, Math.max(width, font.width(line) + 16));
        var wrapped = new ArrayList<FormattedCharSequence>();
        for (var line : lines) wrapped.addAll(font.split(line, width - 12));
        int height = wrapped.size() * 11 + 9;
        int y = Math.clamp(screenHeight / 2 - height - 10, 46, 94);
        for (var line : wrapped) {
            graphics.drawString(font, line, 10, y + 5, MoveEarthUi.TEXT, true);
            y += 11;
        }
    }

    private static String axis(FlightPackets.Telemetry data, int flag) {
        return (data.warnings() & flag) == 0 ? "+" : "–";
    }

    private static int centeredLines(GuiGraphics graphics, Font font, Component line, int center, int y, int maxWidth, int color) {
        var wrapped = font.split(line, maxWidth);
        for (var text : wrapped) {
            graphics.drawString(font, text, center - font.width(text) / 2, y, color, true);
            y += 10;
        }
        return wrapped.size() * 10 + 3;
    }

    private static String number(float value, boolean signed) {
        if (Math.abs(value) < .05F) return "0.0";
        return String.format(Locale.ROOT, signed ? "%+.1f" : "%.1f", value);
    }

    private static Component text(String key, Object... arguments) {
        return Component.translatable("flight.moveearth_addtional.hud." + key, arguments);
    }
}
