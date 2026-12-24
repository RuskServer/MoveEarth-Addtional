package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.platform.InputConstants;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.FleetContacts;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.flight.FlightControl;
import com.ruskserver.moveearth_addtional.flight.FlightAttitude;
import com.ruskserver.moveearth_addtional.flight.FlightPackets;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.Set;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightHud {
    private static final int[] SIGNS = {-1, 1};
    private static final Set<ResourceLocation> FLIGHT_LAYERS = Set.of(
            VanillaGuiLayers.HOTBAR, VanillaGuiLayers.CROSSHAIR, VanillaGuiLayers.JUMP_METER,
            VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.EXPERIENCE_LEVEL, VanillaGuiLayers.SELECTED_ITEM_NAME,
            VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.AIR_LEVEL);
    private static ClientLevel sessionLevel;
    private static LocalPlayer sessionPlayer;
    private static final KeyMapping LOOK = new KeyMapping("key.moveearth_addtional.flight_look",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.moveearth_addtional");
    private static final KeyMapping DIAGNOSTICS = new KeyMapping("key.moveearth_addtional.flight_diagnostics",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.moveearth_addtional");
    private static final KeyMapping DESCEND = new KeyMapping("key.moveearth_addtional.flight_descend",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_CONTROL, "key.categories.moveearth_addtional");
    static final KeyMapping CRUISE = new KeyMapping("key.moveearth_addtional.flight_cruise",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.moveearth_addtional");
    static final KeyMapping CYCLE = new KeyMapping("key.moveearth_addtional.flight_cycle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.moveearth_addtional");
    static final FlightRack RACK = new FlightRack();
    static boolean cruise;
    private static final KeyMapping ENGINE = new KeyMapping("key.moveearth_addtional.flight_engine",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.moveearth_addtional");
    private static final KeyMapping DISMOUNT = new KeyMapping("key.moveearth_addtional.flight_dismount",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.moveearth_addtional");
    private static FlightPackets.Telemetry telemetry;
    private static FlightPackets.WeaponStatus weapon;
    private static FlightPackets.GunSights sights;

    public static void updateSights(FlightPackets.GunSights packet) {
        var game = Minecraft.getInstance();
        updateSession(game);
        var seat = pilotSeat(game);
        if (seat != null && packet.seat() == seat.getId()) sights = packet;
    }
    private static boolean attackPressed;
    private static boolean boostPressed;
    private static boolean lastTrigger;
    private static int activeSeat = -1;
    private static float heading;
    private static float pitch;
    private static boolean freeLook;
    private static boolean details;
    private static int chatOffset;

    private FlightHud() {}

    public static boolean usesEngineKey(KeyMapping binding) {
        var game = Minecraft.getInstance();
        return pilotSeat(game) != null && ENGINE.getKey().equals(binding.getKey());
    }

    public static Component dismountHint() {
        return Component.translatable("flight.moveearth_addtional.hud.leave", DISMOUNT.getTranslatedKeyMessage());
    }

    public static void update(FlightPackets.Telemetry data) {
        var game = Minecraft.getInstance();
        updateSession(game);
        var seat = pilotSeat(game);
        if (seat != null && seat.getId() == data.seat()) {
            telemetry = data;
            FlightSounds.pilot(data);
            FlightMotion.receive(seat, data);
        }
    }

    public static void updateContacts(FleetContacts packet) {
        var game = Minecraft.getInstance();
        updateSession(game);
        var seat = pilotSeat(game);
        if ((seat == null ? FleetContacts.CARRIERS : seat.getId()) == packet.seat()) FleetMarkers.accept(packet);
    }

    public static void updateWeapon(FlightPackets.WeaponStatus status) {
        var game = Minecraft.getInstance();
        updateSession(game);
        var seat = pilotSeat(game);
        if (seat != null && seat.getId() == status.seat()) {
            if (weapon == null || weapon.seat() != status.seat()) RACK.reset();
            weapon = status;
            RACK.sync(status);
        }
    }

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(FlightWheel.KEY);
            event.register(LOOK);
            event.register(DIAGNOSTICS);
            event.register(DESCEND);
            event.register(DISMOUNT);
            event.register(ENGINE);
            event.register(CRUISE);
            event.register(CYCLE);
        }

        @SubscribeEvent
        public static void hud(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.SELECTED_ITEM_NAME,
                    ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "flight_instruments"),
                    (graphics, delta) -> render(graphics));
            event.wrapLayer(VanillaGuiLayers.CHAT, vanilla -> (graphics, delta) -> {
                var game = Minecraft.getInstance();
                if (chatOffset == 0 || game.screen != null || pilotSeat(game) == null) {
                    vanilla.render(graphics, delta);
                    return;
                }
                graphics.pose().pushPose();
                try {
                    graphics.pose().translate(0, -chatOffset, 0);
                    vanilla.render(graphics, delta);
                } finally {
                    graphics.pose().popPose();
                }
            });
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        updateSession(game);
        var seat = pilotSeat(game);
        if (seat == null) {
            reset();
            return;
        }
        if (seat.getId() != activeSeat) {
            cruise = false;
            if (telemetry == null || telemetry.seat() != seat.getId()) {
                if (game.screen == null && game.isWindowActive() && DISMOUNT.consumeClick())
                    PacketDistributor.sendToServer(new FlightPackets.Input(seat.getId(), FlightControl.DISMOUNT, 0, 0));
                return;
            }
            details = false;
            freeLook = false;
            activeSeat = seat.getId();
            heading = telemetry.targetHeading();
            pitch = telemetry.targetPitch();
            game.player.setYRot(heading);
            game.player.setXRot(pitch);
        }
        var config = com.ruskserver.moveearth_addtional.flight.CockpitSettings.decode(telemetry.settings());
        boolean wheel = FlightWheel.tick(seat, telemetry);
        int controls = 0;
        if (game.screen == null && game.isWindowActive()) {
            boolean looking = LOOK.isDown() || config.aircraft() && DESCEND.isDown();
            if (!looking && !wheel) {
                if (freeLook) {
                    game.player.setYRot(heading);
                    game.player.setXRot(pitch);
                }
                float scale = config.sensitivity() / 100f;
                float dx = Mth.wrapDegrees(game.player.getYRot() - heading);
                float dy = game.player.getXRot() - pitch;
                heading = Mth.wrapDegrees(heading + dx * scale);
                pitch = Math.clamp(pitch + dy * scale * (config.inverted() ? -1 : 1),
                        -FlightAttitude.MAX_PITCH, FlightAttitude.MAX_PITCH);
                if (config.levelPitch() && Math.abs(dy) < .001f) pitch -= Math.clamp(pitch, -1f, 1f);
                // Keep the camera on its current turn across the +/-180 degree packet boundary.
                game.player.setYRot(game.player.getYRot() + dx * (scale - 1));
                game.player.setXRot(pitch);
            }
            freeLook = looking;
            while (CYCLE.consumeClick()) {
                if (weapon != null && weapon.seat() == activeSeat && weapon.groups().size() > 9) RACK.next(weapon);
            }
            while (CRUISE.consumeClick()) cruise = !config.aircraft() && !cruise;
            if (game.options.keyUp.isDown()) controls |= FlightControl.FORWARD;
            if (game.options.keyDown.isDown()) controls |= FlightControl.BACK;
            if (game.options.keyLeft.isDown()) controls |= FlightControl.ROLL_LEFT;
            if (game.options.keyRight.isDown()) controls |= FlightControl.ROLL_RIGHT;
            if (game.options.keyJump.isDown()) controls |= FlightControl.ASCEND;
            if (!config.aircraft() && DESCEND.isDown()) controls |= FlightControl.DESCEND;
            if (boostPressed || InputConstants.isKeyDown(game.getWindow().getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT))
                controls |= FlightControl.BOOST;
            if (ENGINE.consumeClick() && game.getConnection().hasChannel(FlightPackets.EngineToggle.TYPE)) {
                cruise = false;
                PacketDistributor.sendToServer(new FlightPackets.EngineToggle(activeSeat));
            }
            if (DISMOUNT.consumeClick()) controls |= FlightControl.DISMOUNT;
            while (DIAGNOSTICS.consumeClick()) details = !details;
        } else {
            cruise = false;
            drainFlightKeys();
        }
        if (FlightWheel.locked() || config.aircraft() || !telemetry.powered() || (controls & (FlightControl.BACK | FlightControl.DISMOUNT)) != 0) cruise = false;
        // The otherwise cancelling pair encodes cruise in the existing input byte.
        int drive = FlightControl.FORWARD | FlightControl.BACK;
        if ((controls & drive) == drive) controls &= ~drive;
        if (cruise) controls |= drive;
        PacketDistributor.sendToServer(new FlightPackets.Input(activeSeat, controls, heading, pitch));
        boostPressed = false;
        if (game.getConnection().hasChannel(FlightPackets.WeaponControl.TYPE)) {
            boolean input = game.screen == null && game.isWindowActive();
            boolean firing = input && !wheel && (attackPressed || game.options.keyAttack.isDown());
            if (firing || lastTrigger) PacketDistributor.sendToServer(new FlightPackets.WeaponControl(activeSeat, firing, RACK.selected()));
            lastTrigger = firing;
        }
        attackPressed = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void turretTrigger(InputEvent.InteractionKeyMappingTriggered event) {
        var game = Minecraft.getInstance();
        if (!event.isAttack() || pilotSeat(game) == null
                || !game.getConnection().hasChannel(FlightPackets.WeaponControl.TYPE)) return;
        attackPressed = true;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void selectWeapon(InputEvent.Key event) {
        int slot = event.getKey() - GLFW.GLFW_KEY_0;
        if (slot < 0 || slot > 9 || event.getAction() == GLFW.GLFW_RELEASE) return;
        var game = Minecraft.getInstance();
        var seat = pilotSeat(game);
        if (seat == null || game.screen != null || !game.isWindowActive()) return;
        for (var key : game.options.keyHotbarSlots) {
            if (key.matches(event.getKey(), event.getScanCode())) {
                while (key.consumeClick()) { }
            }
        }
        if (event.getAction() == GLFW.GLFW_PRESS && weapon != null && weapon.seat() == seat.getId())
            RACK.select(weapon, slot);
    }

    @SubscribeEvent
    public static void boosterTrigger(InputEvent.Key event) {
        if (event.getKey() != GLFW.GLFW_KEY_LEFT_SHIFT || event.getAction() != GLFW.GLFW_PRESS) return;
        var game = Minecraft.getInstance();
        if (game.screen == null && game.isWindowActive() && pilotSeat(game) != null) boostPressed = true;
    }

    @SubscribeEvent
    public static void keepPilotMounted(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        if (event.getEntity().getVehicle() instanceof FlightSeat) event.getInput().shiftKeyDown = false;
    }

    private static FlightSeat pilotSeat(Minecraft game) {
        return game.player != null && game.player.getVehicle() instanceof FlightSeat seat
                && game.getConnection() != null && game.getConnection().hasChannel(FlightPackets.Input.TYPE)
                ? seat : null;
    }

    private static void updateSession(Minecraft game) {
        if (sessionLevel == game.level && sessionPlayer == game.player) return;
        sessionLevel = game.level;
        sessionPlayer = game.player;
        FleetMarkers.clear();
        reset();
    }

    private static void drainFlightKeys() {
        while (CRUISE.consumeClick()) { }
        while (CYCLE.consumeClick()) { }
    }

    private static void reset() {
        FlightWheel.reset();
        cruise = false;
        drainFlightKeys();
        RACK.reset();
        telemetry = null;
        weapon = null;
        sights = null;
        lastTrigger = false;
        attackPressed = false;
        boostPressed = false;
        activeSeat = -1;
        details = false;
        freeLook = false;
        while (DIAGNOSTICS.consumeClick()) { }
        while (DISMOUNT.consumeClick()) { }
        while (ENGINE.consumeClick()) { }
    }

    @SubscribeEvent
    public static void hideVanillaFlightLayers(RenderGuiLayerEvent.Pre event) {
        if (FLIGHT_LAYERS.contains(event.getName()) && pilotSeat(Minecraft.getInstance()) != null) event.setCanceled(true);
    }

    private static void render(GuiGraphics graphics) {
        chatOffset = 0;
        var game = Minecraft.getInstance();
        updateSession(game);
        var seat = pilotSeat(game);
        if (game.player == null || game.options.hideGui || game.screen != null) return;
        var camera = game.gameRenderer.getMainCamera();
        if (!FlightWheel.open() && AirScoreHud.draw(graphics, game)) return;
        int top = FlightWheel.open() ? 26 : AirScoreHud.active(game) ? 43 : SiegeHud.draw(graphics, game, seat != null);
        if (!FlightWheel.open()) {
            if (!game.player.isSpectator()) FleetMarkers.draw(graphics, game.font, camera,
                    seat == null ? game.player.position() : seat.position(), seat == null ? FleetContacts.CARRIERS : seat.getId(), top);
        }
        if (seat == null) return;
        var data = telemetry;
        if (data == null || seat.getId() != data.seat() || seat.getId() != activeSeat) {
            FlightInstruments.waiting(graphics, game.font, DISMOUNT.getTranslatedKeyMessage());
            chatOffset = 14;
            return;
        }
        if (FlightWheel.open()) {
            FlightWheel.draw(graphics, data);
            return;
        }
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        var target = project(Vec3.directionFromRotation(pitch, heading), camera, width, height);
        var current = project(nose(seat, camera, data), camera, width, height);
        ring(graphics, target, 9, 0xff172130);
        ring(graphics, target, 8, MoveEarthUi.GOLD);
        crosshair(graphics, current);
        var armament = weapon != null && weapon.seat() == seat.getId() ? weapon : null;
        if (armament != null && sights != null && sights.seat() == seat.getId()) {
            var frame = LunarClient.renderFrame(seat.cockpit(),camera.getPartialTickTime()).orElse(null);
            if (frame != null) {
                for (var sight : sights.mounts()) {
                    if (sight.group() < 0 || sight.group() >= armament.groups().size()) continue;
                    var design = armament.groups().get(sight.group()).design();
                    if (RACK.selected() != null && !RACK.selected().equals(design)) continue;
                    var muzzle = com.ruskserver.moveearth_addtional.flight.CannonAxis.muzzle(
                            sight.rear(),sight.facing(),sight.length(),design);
                    var reference = muzzle.relative(sight.facing(),150);
                    aimRing(graphics,camera,frame.transform().toWorld(reference).subtract(camera.getPosition()));
                }
            }
        }
        chatOffset = FlightInstruments.draw(graphics, game, data, armament, details, freeLook, top, ((data.settings() & 1) != 0 ? DESCEND : LOOK).getTranslatedKeyMessage(),
                DIAGNOSTICS.getTranslatedKeyMessage(), DISMOUNT.getTranslatedKeyMessage());
    }

    private static void aimRing(GuiGraphics graphics, Camera camera, Vec3 ray) {
        if (ray.dot(new Vec3(camera.getLookVector())) <= .01) return;
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        var point = project(ray,camera,width,height);
        if (point.x() <= 12 || point.y() <= 12 || point.x() >= width-12 || point.y() >= height-12) return;
        int radius = height < 520 ? 2 : 3;
        ring(graphics,point,radius+1,0xff18384e);
        ring(graphics,point,radius,0xff51efff);
    }

    private static Vec3 nose(FlightSeat seat, Camera camera, FlightPackets.Telemetry data) {
        var frame = LunarClient.renderFrame(seat.cockpit(), camera.getPartialTickTime()).orElse(null);
        var state = seat.level().getBlockState(seat.cockpit());
        if (frame == null || !state.hasProperty(BlockStateProperties.FACING))
            return Vec3.directionFromRotation(data.pitch(), data.heading());
        Direction facing = state.getValue(BlockStateProperties.FACING);
        var transform = frame.transform();
        return transform.toWorld(Vec3.atLowerCornerOf(facing.getNormal())).subtract(transform.origin());
    }

    private record Marker(int x, int y) {}

    private static Marker project(Vec3 direction, Camera camera, int width, int height) {
        double depth = Math.max(.01, direction.dot(new Vec3(camera.getLookVector())));
        double scale = height * .5 / Math.tan(Math.toRadians(FlightCamera.fieldOfView()) * .5);
        double x = -direction.dot(new Vec3(camera.getLeftVector())) * scale / depth;
        double y = -direction.dot(new Vec3(camera.getUpVector())) * scale / depth;
        double fit = Math.max(1, Math.max(Math.abs(x) / Math.max(1, width * .5 - 12),
                Math.abs(y) / Math.max(1, height * .5 - 12)));
        return new Marker((int) Math.round(width * .5 + x / fit), (int) Math.round(height * .5 + y / fit));
    }

    private static void crosshair(GuiGraphics graphics, Marker marker) {
        int x = marker.x(), y = marker.y();
        graphics.fill(x - 7, y - 1, x + 8, y + 2, 0xff172130);
        graphics.fill(x - 1, y - 7, x + 2, y + 8, 0xff172130);
        graphics.fill(x - 6, y, x + 7, y + 1, MoveEarthUi.TEXT);
        graphics.fill(x, y - 6, x + 1, y + 7, MoveEarthUi.TEXT);
    }

    private static void ring(GuiGraphics graphics, Marker center, int radius, int color) {
        int x = radius, y = 0, error = 1 - radius;
        while (y <= x) {
            for (int dx : SIGNS) for (int dy : SIGNS) {
                int px = center.x() + dx * x, py = center.y() + dy * y;
                graphics.fill(px, py, px + 1, py + 1, color);
                px = center.x() + dx * y;
                py = center.y() + dy * x;
                graphics.fill(px, py, px + 1, py + 1, color);
            }
            y++;
            if (error < 0) error += 2 * y + 1;
            else error += 2 * (y - --x) + 1;
        }
    }
}
