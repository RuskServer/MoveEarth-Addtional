package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.FlightVisualPackets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.io.IOException;
import java.util.ArrayDeque;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightSparks {
    private static final int MAX_BURSTS = 64;
    private static final int ATTACH_TIMEOUT_MS = 180;
    private static final int LIFETIME_MS = 760;
    private static final int FLASH = 63;
    private static final double RANGE = 96;
    private static final ArrayDeque<Pending> PENDING = new ArrayDeque<>();
    private static final ArrayDeque<Burst> BURSTS = new ArrayDeque<>();
    private static ClientLevel activeLevel;
    private static ShaderInstance shader;
    private static final RenderType SPARKS = RenderType.create("moveearth_flight_stress_sparks",
            DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 4096, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    private record Pending(FlightVisualPackets.HullSparks packet, long received) {}
    private record Burst(Vec3 position, Vec3 normal, Vec3 drift, int intensity, int seed, long started) {}

    private FlightSparks() {}

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) {
            shader = null;
            var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "flight_stress_sparks");
            try {
                var program = new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.PARTICLE);
                event.registerShader(program, loaded -> shader = loaded);
            } catch (IOException exception) {
                LogUtils.getLogger().warn("Could not load flight stress spark shader", exception);
            }
        }
    }

    public static void spawn(FlightVisualPackets.StressSparks packet) {
        if (valid(packet)) emit(packet, packet.position(), packet.normal(), Util.getMillis());
    }

    public static void spawn(FlightVisualPackets.HullSparks packet) {
        if (!valid(packet.local())) return;
        if (PENDING.size() >= MAX_BURSTS) PENDING.removeFirst();
        PENDING.addLast(new Pending(packet, Util.getMillis()));
    }

    private static boolean valid(FlightVisualPackets.StressSparks packet) {
        changeLevel(Minecraft.getInstance().level);
        return activeLevel != null && activeLevel.dimension().location().equals(packet.dimension())
                && packet.intensity() >= 0 && packet.intensity() <= 2
                && Double.isFinite(packet.position().lengthSqr()) && Double.isFinite(packet.velocity().lengthSqr())
                && Math.abs(packet.normal().lengthSqr() - 1) < .25;
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        changeLevel(null);
    }

    private static void changeLevel(ClientLevel next) {
        if (activeLevel == next) return;
        PENDING.clear();
        BURSTS.clear();
        activeLevel = next;
    }

    private static void emit(FlightVisualPackets.StressSparks packet, Vec3 position, Vec3 normal, long now) {
        var random = activeLevel.random;
        if (shader == null) {
            int count = 6 + 8 * packet.intensity();
            for (int i = 0; i < count; i++) {
                activeLevel.addParticle(ParticleTypes.ELECTRIC_SPARK, position.x, position.y, position.z,
                        random.nextGaussian() * .16, random.nextGaussian() * .16, random.nextGaussian() * .16);
            }
            return;
        }
        var drift = packet.velocity().scale(.33);
        if (drift.lengthSqr() > 144) drift = drift.normalize().scale(12);
        if (BURSTS.size() >= MAX_BURSTS) BURSTS.removeFirst();
        BURSTS.addLast(new Burst(position, normal.normalize(), drift, packet.intensity(), random.nextInt(128), now));
    }

    private static void resolveAttachments(int renderTick, long now) {
        for (var iterator = PENDING.iterator(); iterator.hasNext();) {
            var pending = iterator.next();
            if (now - pending.received() > ATTACH_TIMEOUT_MS) {
                iterator.remove();
                continue;
            }
            var packet = pending.packet();
            var hull = VehicleRenderFrame.rendered(packet.anchor(), renderTick);
            if (hull == null) continue;
            iterator.remove();
            if (!VehicleRenderFrame.matches(hull, packet.generation())) continue;
            var pose = hull.transform();
            var local = packet.local();
            emit(local, pose.toWorld(local.position()), VehicleRenderFrame.direction(pose, local.normal()), now);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var minecraft = Minecraft.getInstance();
        changeLevel(minecraft.level);
        if (activeLevel == null) return;
        long now = Util.getMillis();
        if (!PENDING.isEmpty()) resolveAttachments(event.getRenderTick(), now);
        BURSTS.removeIf(burst -> now - burst.started() >= LIFETIME_MS);
        if (shader == null || BURSTS.isEmpty()) return;

        shader.safeGetUniform("SparkView").set(event.getModelViewMatrix());
        shader.safeGetUniform("SparkProjection").set(event.getProjectionMatrix());
        var camera = event.getCamera().getPosition();
        var settings = minecraft.options.particles().get();
        var buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = null;
        for (var burst : BURSTS) {
            int age = (int) (now - burst.started());
            var origin = burst.position().add(burst.drift().scale(age * .001));
            double distance = camera.distanceTo(origin);
            if (distance >= RANGE || !event.getFrustum().isVisible(AABB.ofSize(origin, 18, 18, 18))) continue;
            if (consumer == null) consumer = buffers.getBuffer(SPARKS);
            int count = switch (burst.intensity()) {
                case 0 -> 7;
                case 1 -> 16;
                default -> 42;
            };
            if (settings == ParticleStatus.MINIMAL || distance > 48) count /= 3;
            else if (settings == ParticleStatus.DECREASED) count = count * 2 / 3;
            var relative = origin.subtract(camera);
            var normal = burst.normal().scale(.5).add(.5, .5, .5);
            int opacity = (int) (255 * Math.clamp((RANGE - distance) / 20.0, 0, 1));
            int packed = burst.seed() << 8 | burst.intensity() << 6;
            for (int i = 0; i < count; i++) quad(consumer, relative, normal, opacity, age, packed | i);
            if (burst.intensity() == 2 && age < 160) quad(consumer, relative, normal, opacity, age, packed | FLASH);
        }
        if (consumer != null) buffers.endBatch(SPARKS);
    }

    private static void quad(VertexConsumer out, Vec3 origin, Vec3 normal, int opacity, int age, int packed) {
        vertex(out, origin, normal, opacity, 0, 0, age, packed);
        vertex(out, origin, normal, opacity, 1, 0, age, packed);
        vertex(out, origin, normal, opacity, 1, 1, age, packed);
        vertex(out, origin, normal, opacity, 0, 1, age, packed);
    }

    /** Pack the burst age and per-ray parameters into the integer fields of the particle vertex format. */
    private static void vertex(VertexConsumer out, Vec3 origin, Vec3 normal, int opacity,
                               float u, float v, int age, int packed) {
        out.addVertex((float) origin.x, (float) origin.y, (float) origin.z).setUv(u, v)
                .setColor((int) (255 * normal.x), (int) (255 * normal.y), (int) (255 * normal.z), opacity)
                .setUv2(age, packed);
    }
}
