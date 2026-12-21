package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightCamera {
    private static CameraType previousView;
    private static double zoom = 1;
    private static double verticalFov = 70;

    private static double framingFov = 70;

    private FlightCamera() {}

    private static FlightSeat seat(Entity viewer) {
        return viewer != null && viewer == Minecraft.getInstance().player
                && viewer.getVehicle() instanceof FlightSeat seat ? seat : null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        FlightMotion.tick(seat(game.player));
        if (seat(game.player) != null) {
            if (previousView == null) {
                previousView = game.options.getCameraType();
                zoom = 1;
                framingFov = verticalFov = game.options.fov().get();
            }
            var view = zoom <= .45 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
            if (game.options.getCameraType() != view) {
                game.options.setCameraType(view);
                game.gameRenderer.checkEntityPostEffect(game.getCameraEntity());
            }
        } else if (previousView != null) {
            game.options.setCameraType(previousView);
            game.gameRenderer.checkEntityPostEffect(game.getCameraEntity());
            previousView = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        var game = Minecraft.getInstance();
        if (game.screen != null || seat(game.player) == null || event.getScrollDeltaY() == 0) return;
        zoom = Math.clamp(zoom * Math.pow(.86, event.getScrollDeltaY()), .45, 2.5);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        if (seat(event.getCamera().getEntity()) == null) {
            verticalFov = Math.clamp(event.getFOV(), 1, 170);
        } else {
            framingFov = Math.clamp(event.getFOV(), 1, 170);
            verticalFov = Math.clamp(framingFov + FlightMotion.current().fov(), 1, 170);
            event.setFOV(verticalFov);
        }
    }

    @SubscribeEvent
    public static void angle(ViewportEvent.ComputeCameraAngles event) {
        var game = Minecraft.getInstance();
        var viewer = seat(event.getCamera().getEntity());
        if (viewer == null) return;
        var motion = FlightMotion.current();
        double t = viewer.tickCount + event.getPartialTick();
        boolean third = game.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
        double amplitude = motion.shake() * (third ? 1 : .45);
        event.setYaw(event.getYaw() + (float)(amplitude*Math.sin(2.83*t) + (third ? motion.yaw()*.6 : 0)));
        event.setPitch((float)Math.clamp(event.getPitch()+amplitude*Math.cos(3.71*t),-90,90));
        if (third)
            event.setPitch(Math.clamp(event.getPitch() + 10, -85, 85));
    }

    static double fieldOfView() {
        return verticalFov;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void distance(CalculateDetachedCameraDistanceEvent event) {
        var camera = event.getCamera();
        var seat = seat(camera.getEntity());
        if (seat == null || event.isCameraFlipped()) return;
        var frame = LunarClient.renderFrame(seat.cockpit(), camera.getPartialTickTime()).orElse(null);
        var window = Minecraft.getInstance().getWindow();
        double aspect = (double) Math.max(1, window.getWidth()) / Math.max(1, window.getHeight());
        double vertical = Math.toRadians(framingFov) * .5;
        double halfFov = Math.min(vertical, Math.atan(Math.tan(vertical) * aspect));
        double radius = 3;
        if (frame != null) {
            var bounds = frame.localBounds().inflate(.5);
            radius = Math.hypot(Math.hypot(bounds.getXsize(), bounds.getYsize()), bounds.getZsize()) * .5;
        }
        double distance = Math.max(5, radius / Math.sin(halfFov) * 1.16 + .75) * zoom * (1 + FlightMotion.current().pull());
        event.setDistance((float) (distance / Math.max(.01, event.getEntityScalingFactor())));
    }

    public static Vec3 anchor(Entity viewer, float partialTick) {
        var seat = seat(viewer);
        if (seat == null) return null;
        return LunarClient.renderFrame(seat.cockpit(), partialTick)
                .map(frame -> frame.transform().toWorld(frame.localBounds().getCenter())).orElse(null);
    }
}
