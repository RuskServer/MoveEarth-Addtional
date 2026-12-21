package com.ruskserver.lunar.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.lunar.LunarMod;
import com.ruskserver.lunar.network.WalkPackets;
import com.ruskserver.lunar.ship.Ship;
import com.ruskserver.lunar.ship.ShipMotion;
import com.ruskserver.lunar.ship.ShipWalk;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

@EventBusSubscriber(modid = LunarMod.ID, value = Dist.CLIENT)
public final class ShipWalkClient {
    private record Sample(WalkPackets.Feet feet, Vec3 previous, int tick) {}
    private record View(Vec3 up, Vec3 offset, Ship.Pose current, Ship.Pose rendered) {}
    private static final WeakHashMap<Player, Sample> samples = new WeakHashMap<>();

    private ShipWalkClient() {}
    static void clear() { samples.clear(); }

    public static void receive(WalkPackets.Feet data) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(data.player()) instanceof Player player) || player.isLocalPlayer()) return;
        if (data.slot() < 0) {
            samples.remove(player);
            return;
        }
        var old = samples.get(player);
        var from = old != null && old.feet.generation() == data.generation() && player.tickCount - old.tick <= 3
                && old.feet.local().distanceToSqr(data.local()) < 4 ? old.feet.local() : data.local();
        samples.put(player, new Sample(data, from, player.tickCount));
    }

    public static void send(Player player) {
        var origin = ShipMotion.walkingOn(player);
        if (origin == null) return;
        var ship = ShipClient.walkingShip(ShipyardCircuit.slotAt(origin));
        var connection = Minecraft.getInstance().getConnection();
        if (ship != null && ship.current != null && connection != null && connection.hasChannel(WalkPackets.Frame.TYPE))
            PacketDistributor.sendToServer(new WalkPackets.Frame(ship.current.generation(), ship.current.tick()));
    }

    // Keep the actual view direction (and therefore targeting) in the same frame as the rendered camera.
    public static void rotate(Player player, Ship.Pose before, Ship.Pose after) {
        var look = player.getLookAngle();
        var direction = ShipWalk.direction(before, after, look);
        float yaw = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float)Math.toDegrees(Math.atan2(-direction.y, direction.horizontalDistance()));
        float change = Mth.wrapDegrees(yaw - player.getYRot());
        player.setYRot(player.getYRot() + change);
        player.setXRot(pitch);
        player.yBodyRot += change;
        player.yHeadRot += change;
    }

    private static View view(Player player, float t) {
        if (player.isPassenger() || player.isSleeping() || player.isSpectator() || !player.isAlive()) return null;
        var world = player.getPosition(t);
        if (player.isLocalPlayer()) {
            var origin = ShipMotion.walkingOn(player);
            if (origin == null) return null;
            var ship = ShipClient.walkingShip(ShipyardCircuit.slotAt(origin));
            if (ship == null || ship.current == null || ship.previousPose == null) return null;
            var last = ship.previousPose;
            var now = ship.current.pose();
            var rendered = last.interpolate(now, t);
            var feet = ShipWalk.interpolate(last, now, rendered, new Vec3(player.xo, player.yo, player.zo), player.position(), t);
            return new View(ShipWalk.up(rendered), feet.subtract(world), now, rendered);
        }
        var sample = samples.get(player);
        if (sample == null || player.tickCount - sample.tick > 5) return null;
        var ship = ShipClient.walkingShip(sample.feet.slot());
        if (ship == null || ship.current == null || ship.current.generation() != sample.feet.generation()) return null;
        var pose = ship.previousPose == null ? ship.current.pose() : ship.previousPose.interpolate(ship.current.pose(), t);
        var feet = ShipWalk.project(pose, sample.previous.lerp(sample.feet.local(),
                player.tickCount == sample.tick ? t : 1f));
        return new View(ShipWalk.up(pose), feet.subtract(world), ship.current.pose(), pose);
    }

    public static Vec3 cameraShift(Player player, float partial, double height) {
        var frame = view(player, partial);
        return frame == null ? Vec3.ZERO : frame.offset.add(ShipWalk.offset(frame.up, height));
    }

    @SubscribeEvent
    public static void roll(ViewportEvent.ComputeCameraAngles event) {
        if (!(event.getCamera().getEntity() instanceof Player player) || !player.isLocalPlayer()) return;
        var frame = view(player, (float)event.getPartialTick());
        if (frame == null) return;
        // LocalPlayer returns the latest tick angle even for intermediate render frames.
        // Undo only the unapplied portion of the hull turn, leaving mouse input responsive.
        var look = Vec3.directionFromRotation(event.getPitch(), event.getYaw());
        var direction = ShipWalk.direction(frame.current, frame.rendered, look);
        if (direction.horizontalDistanceSqr() > 1e-8) {
            float yaw = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
            event.setYaw(event.getYaw() + Mth.wrapDegrees(yaw - event.getYaw()));
            event.setPitch((float)Math.toDegrees(Math.atan2(-direction.y, direction.horizontalDistance())));
        }
        var left = Vec3.directionFromRotation(0, event.getYaw() - 90);
        var up = Vec3.directionFromRotation(event.getPitch() - 90, event.getYaw());
        double vertical = frame.up.dot(up);
        if (Math.abs(vertical) + Math.abs(frame.up.dot(left)) > 1e-5) event.setRoll(event.getRoll() - (float)Math.toDegrees(Math.atan2(frame.up.dot(left), vertical)));
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void render(RenderPlayerEvent.Pre event) {
        if (Minecraft.getInstance().screen != null && event.getEntity().isLocalPlayer()) return;
        var frame = view(event.getEntity(), event.getPartialTick());
        if (frame == null) return;
        PoseStack stack = event.getPoseStack();
        stack.translate(frame.offset.x, frame.offset.y, frame.offset.z);
        stack.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float)frame.up.x, (float)frame.up.y, (float)frame.up.z));
    }
}
