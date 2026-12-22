package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.platform.InputConstants;
import com.ruskserver.moveearth_addtional.flight.*;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class FlightWheel {
    public enum Context implements IKeyConflictContext {
        PILOT, FOOT;
        public boolean isActive() {
            var mc = Minecraft.getInstance();
            return mc.screen == null && mc.player != null && (mc.player.getVehicle() instanceof FlightSeat) == (this == PILOT);
        }
        public boolean conflicts(IKeyConflictContext other) { return !(other instanceof Context) || this == other; }
    }

    static final KeyMapping KEY = new KeyMapping("key.moveearth_addtional.flight_actions", Context.PILOT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.moveearth_addtional");
    enum Action { ENGINE, CRUISE, BEAM, DOCK, MODE, LIGHTS }
    static final Action[] ACTIONS = Action.values();
    private static HandlingControls.Status devices;
    private static FlightSeat owner;
    private static FlightWheelLayout layout = new FlightWheelLayout(0);
    private static HandlingControls.Availability targets;
    private static int nextScan;

    public static void targets(HandlingControls.Availability result) {
        if (owner != null && owner.getId() == result.seat()) targets = result;
    }

    private static int mask(FlightPackets.Telemetry data) {
        int bits = 0;
        for (Action action : ACTIONS) if (enabled(action,data)) bits |= 1 << action.ordinal();
        return bits;
    }
    private static long start;
    static double x, y;
    private static boolean waitForRelease;

    // Reserve the press before shared bindings (e.g. Curios) enqueue their own clicks.
    // Vanilla still receives releases to clear every binding even after dismount.
    public static boolean consume(long window, int key, int scan, int action) {
        var mc = Minecraft.getInstance();
        if (action == GLFW.GLFW_RELEASE || window != mc.getWindow().getWindow()
                || !Context.PILOT.isActive() || !mc.isWindowActive() || mc.getOverlay() != null
                || !KEY.matches(key, scan) || KEY.isUnbound()) return false;
        if (action == GLFW.GLFW_PRESS) KEY.setDown(true);
        return true;
    }

    public static void update(HandlingControls.Status data) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() instanceof FlightSeat seat && seat.getId() == data.seat())
            devices = data;
    }

    static void reset() {
        owner = null;
        devices = null;
        waitForRelease = KEY.isDown();
        while (KEY.consumeClick()) { }
    }

    public static boolean move(double dx, double dy) {
        if (owner == null || !Context.PILOT.isActive() || !Minecraft.getInstance().isWindowActive()) return false;
        x += dx;
        y += dy;
        double scale = Math.max(1, Math.hypot(x,y)/90);
        x /= scale;
        y /= scale;
        return true;
    }

    static boolean open() { return owner != null && Util.getMillis() - start >= 125; }
    static boolean locked() { return devices != null && devices.dock() == 2; }

    static boolean tick(FlightSeat seat, FlightPackets.Telemetry data) {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick()) { }
        if (devices != null && devices.seat() != seat.getId()) devices = null;
        boolean held = KEY.isDown();
        if (!mc.isWindowActive() || mc.screen != null || mc.getOverlay() != null || mc.options.hideGui
                || owner != null && owner != seat || mc.player == null || !mc.player.isAlive()) {
            owner = null;
            waitForRelease = held;
            return false;
        }
        if (!held) waitForRelease = false;
        if (waitForRelease) return false;
        if (held && owner == null) {
            owner = seat;
            start = Util.getMillis();
            targets = null;
            nextScan = 0;
            layout = new FlightWheelLayout(mask(data));
            x = y = 0;
        }
        if (owner == null) return false;
        if (held && devices != null && mc.player.tickCount >= nextScan
                && devices.emitters()>0 && devices.carried()==0
                && mc.getConnection().hasChannel(HandlingControls.Availability.TYPE)) {
            nextScan = mc.player.tickCount + 6;
            PacketDistributor.sendToServer(new HandlingControls.Availability(seat.getId(),false,false));
        }
        int visible = mask(data);
        if (visible != layout.mask()) {
            // A new sector must never inherit a selection from a different action.
            if (open()) x = y = 0;
            layout = new FlightWheelLayout(visible);
        }
        if (!held) {
            int index = layout.select(x,y);
            if (open() && index >= 0) perform(ACTIONS[layout.action(index)], seat.getId());
            owner = null;
        }
        return true;
    }

    private static boolean enabled(Action a, FlightPackets.Telemetry t) {
        var net = Minecraft.getInstance().getConnection();
        return net != null && switch (a) {
            case ENGINE -> net.hasChannel(FlightPackets.EngineToggle.TYPE);
            case CRUISE -> !locked() && t.powered() && !CockpitSettings.decode(t.settings()).aircraft();
            case BEAM -> devices != null && devices.emitters()>0
                    && (devices.carried()>0 || targets != null && targets.capture()) && net.hasChannel(HandlingControls.Command.TYPE);
            case DOCK -> devices != null && devices.dock() >= 0
                    && net.hasChannel(HandlingControls.Command.TYPE);
            case LIGHTS -> devices != null && devices.lights()>=0 && net.hasChannel(HandlingControls.Lamps.TYPE);
            case MODE -> net.hasChannel(HandlingControls.Setting.TYPE);
        };
    }

    static boolean active(Action a, FlightPackets.Telemetry data) {
        var s = CockpitSettings.decode(data.settings());
        return switch (a) {
            case ENGINE -> data.powered();
            case CRUISE -> FlightHud.cruise;
            case BEAM -> devices != null && devices.carried()>0;
            case DOCK -> devices != null && devices.dock() > 0;
            case LIGHTS -> devices != null && devices.lights()>0;
            case MODE -> s.aircraft();
        };
    }

    private static void perform(Action a, int id) {
        switch (a) {
            case ENGINE -> {
                FlightHud.cruise = false;
                PacketDistributor.sendToServer(new FlightPackets.EngineToggle(id));
            }
            case CRUISE -> FlightHud.cruise = !FlightHud.cruise;
            case BEAM, DOCK -> {
                if (a == Action.DOCK) FlightHud.cruise = false;
                PacketDistributor.sendToServer(new HandlingControls.Command(id, a == Action.DOCK));
            }
            case LIGHTS -> PacketDistributor.sendToServer(new HandlingControls.Lamps(id));
            case MODE -> {
                FlightHud.cruise = false;
                PacketDistributor.sendToServer(new HandlingControls.Setting(id, true));
            }
        }
    }

    static Component text(String key, Object... args) {
        return Component.translatable("flight.moveearth_addtional.wheel." + key,args);
    }

    static Component status(Action a, FlightPackets.Telemetry t) {
        boolean on = active(a,t);
        return switch (a) {
            case BEAM -> text(on ? "cargo" : "ready_beam",devices.carried(), devices.emitters());
            case DOCK -> text(locked() ? "locked" : on ? "waiting" : "off");
            case MODE -> text(on ? "plane" : "ship");
            default -> text(on ? "on" : "off");
        };
    }

    static void draw(GuiGraphics g, FlightPackets.Telemetry data) {
        FlightWheelView.draw(g, data, layout);
    }
}
