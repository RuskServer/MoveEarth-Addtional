package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.CannonShotProfile;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets;
import net.minecraft.Util;
import com.ruskserver.moveearth_addtional.client.flight.CannonMotion;
import com.ruskserver.moveearth_addtional.client.flight.TurretDisplayRenderer;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.ArrayDeque;

import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.SHOTS_RENDER;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.SMOKE_RENDER;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.asVec;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.available;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.prepare;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.strip;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightGunEffects {
    private static final int MAX_SHOTS = 256;
    private static final int TRACE_FADE_MS = 60;
    private static final ArrayDeque<Shot> SHOTS = new ArrayDeque<>();
    private static ClientLevel activeLevel;

    private static final class Shot {
        final BlockPos anchor;
        final int generation;
        final CannonEffectPackets.GunShot round;
        final long received;
        final int seed;
        final CannonShotProfile profile;
        final int flashMillis, smokeMillis;
        final double flashScale, smokeScale, tracerSpeed, tracerWidth, tracerTrail;
        Vec3 tracerStart;
        Vec3 smokeAxis;
        double tracerLength;

        Shot(CannonEffectPackets.GunEffects volley, CannonEffectPackets.GunShot round, long received, int seed) {
            anchor = volley.anchor();
            generation = volley.generation();
            this.round = round;
            this.received = received;
            this.seed = seed;
            profile = round.profile();
            flashMillis = profile.flashMillis();
            smokeMillis = profile.smokeMillis();
            flashScale = profile.flashScale() * CannonEffectRenderer.VISUAL_SCALE;
            smokeScale = profile.smokeScale() * CannonEffectRenderer.VISUAL_SCALE;
            tracerSpeed = profile.tracerSpeed();
            tracerWidth = profile.tracerWidthScale() * CannonEffectRenderer.VISUAL_SCALE;
            tracerTrail = profile.tracerLength() * CannonEffectRenderer.VISUAL_SCALE;
            tracerLength = round.muzzle().distanceTo(round.endpoint());
        }

        double tracerDuration() {
            return tracerLength / tracerSpeed;
        }
    }

    private FlightGunEffects() {}

    public static void spawnGround(CannonEffectPackets.GunEffects volley) {
        spawn(volley, volley.anchor());
    }

    public static void spawn(CannonEffectPackets.GunEffects volley) {
        spawn(volley, null);
    }

    private static void spawn(CannonEffectPackets.GunEffects volley, BlockPos ground) {
        changeLevel(Minecraft.getInstance().level);
        if (activeLevel == null || !activeLevel.dimension().location().equals(volley.dimension())) return;
        long now = Util.getMillis();
        if (ground != null) volley = new CannonEffectPackets.GunEffects(volley.dimension(), null, 0, volley.shots());
        for (var shot : volley.shots()) {
            if (!Double.isFinite(shot.localMuzzle().lengthSqr())
                    || !Double.isFinite(shot.muzzle().lengthSqr())
                    || !(shot.muzzle().distanceToSqr(shot.endpoint()) <= CannonShotProfile.MAX_TRACE_RANGE * CannonShotProfile.MAX_TRACE_RANGE + .01)) continue;
            var key = ground == null ? volley.anchor().offset(BlockPos.containing(shot.localMuzzle())) : ground;
            CannonMotion.play(key, shot.profile(), now);
            if (ground != null && activeLevel.hasChunkAt(ground)
                    && activeLevel.getBlockEntity(ground) instanceof TurretDisplayEntity display) {
                var tip = TurretDisplayRenderer.tip(display, shot.muzzle());
                shot = new CannonEffectPackets.GunShot(tip, shot.facing(), tip, shot.endpoint(), shot.profile());
            }
            var effect = new Shot(volley, shot, now, activeLevel.random.nextInt(256));
            CannonReports.queue(volley, shot, now);
            if (!available()) {
                var muzzle = shot.muzzle();
                activeLevel.addParticle(ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z, 0, 0, 0);
                int count = Math.clamp((int) (5 * effect.tracerWidth), 3, 11);
                for (int i = 1; i <= count; i++) {
                    var p = muzzle.lerp(shot.endpoint(), (double) i / count);
                    activeLevel.addParticle(ParticleTypes.CRIT, p.x, p.y, p.z, 0, 0, 0);
                }
                if (effect.smokeScale > .8) {
                    for (int i = 0; i < (int) (effect.profile.smokeScale() * 3); i++) {
                        var random = activeLevel.random;
                        activeLevel.addParticle(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z,
                                (random.nextDouble() - .5) * .13, .05, (random.nextDouble() - .5) * .13);
                    }
                }
                continue;
            }
            if (SHOTS.size() >= MAX_SHOTS) SHOTS.removeFirst();
            SHOTS.addLast(effect);
        }
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        changeLevel(null);
    }

    private record Trace(Vec3 origin, Vec3 axis, double length, CannonShotProfile profile, long start) {}
    private static final ArrayDeque<Trace> TRACES = new ArrayDeque<>();

    public static void distant(CannonEffectPackets.DistantRound round) {
        var game = Minecraft.getInstance();
        changeLevel(game.level);
        if (activeLevel == null || !round.dimension().equals(activeLevel.dimension().location())) return;
        var path = round.end().subtract(round.origin());
        double length = path.length();
        if (!Double.isFinite(length) || length > CannonShotProfile.MAX_TRACE_RANGE + .001) return;
        if (game.player != null && game.player.distanceToSqr(round.origin()) <= 600 * 600)
            distant(new CannonEffectPackets.DistantFlash(round.dimension(), round.origin(), round.profile().caliber(), 0, false));
        if (length < .08) return;
        if (TRACES.size() >= 256) TRACES.removeFirst();
        TRACES.addLast(new Trace(round.origin(), path.scale(1 / length), length, round.profile(), Util.getMillis()));
    }

    private record Flash(CannonEffectPackets.DistantFlash event,long start,int seed) {}
    private static final ArrayDeque<Flash> FLASHES=new ArrayDeque<>();
    public static void distant(CannonEffectPackets.DistantFlash flash) {
        changeLevel(Minecraft.getInstance().level);
        if(activeLevel==null || !flash.dimension().equals(activeLevel.dimension().location())
                || !Double.isFinite(flash.point().lengthSqr())) return;
        if(FLASHES.size()>=128) FLASHES.removeFirst();
        FLASHES.addLast(new Flash(flash,Util.getMillis()+Math.clamp(flash.delay(),0,10000),activeLevel.random.nextInt(256)));
    }

    private static void changeLevel(ClientLevel level) {
        if (activeLevel == level) return;
        SHOTS.clear();
        TRACES.clear();
        FLASHES.clear();
        CannonReports.clear();
        CannonMotion.clear();
        FlightImpactEffects.changeLevel(level);
        activeLevel = level;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var minecraft = Minecraft.getInstance();
        changeLevel(minecraft.level);
        boolean mainCamera = event.getCamera() == minecraft.gameRenderer.getMainCamera();
        if (CannonReports.pending() && !mainCamera) return;
        CannonReports.play(activeLevel, event.getRenderTick());

        boolean impacts = mainCamera && FlightImpactEffects.active();
        if (SHOTS.isEmpty() && FLASHES.isEmpty() && TRACES.isEmpty() && !impacts) return;
        boolean shaderReady = prepare(event);
        if (impacts) FlightImpactEffects.render(event, shaderReady);
        if (!shaderReady) { TRACES.clear(); FLASHES.clear(); return; }

        long now = Util.getMillis();
        var camera = event.getCamera().getPosition();
        var rotation = event.getCamera().rotation();
        var right = asVec(rotation.transform(new Vector3f(1, 0, 0)));
        var up = asVec(rotation.transform(new Vector3f(0, 1, 0)));
        var buffers = minecraft.renderBuffers().bufferSource();
        SHOTS.removeIf(shot -> now - shot.received >= Math.max(shot.smokeMillis, shot.tracerDuration() + TRACE_FADE_MS));
        if(!FLASHES.isEmpty()) {
            VertexConsumer far=null;
            var it=FLASHES.iterator();
            while(it.hasNext()) {
                var flash=it.next();
                var f=flash.event();
                long age=now-flash.start();
                if(age<0) continue;
                int life=f.impact()?450:180;
                if(age>=life) { it.remove(); continue; }
                var delta=f.point().subtract(camera);
                double distance=delta.length();
                if(distance<1 || distance>650) continue;
                double size=Math.max(distance*.006,1.2+Math.clamp(f.caliber(),20,460)*.013);
                int t=(int)(age*255/life);
                if(far==null) far=buffers.getBuffer(SHOTS_RENDER);
                if(f.impact()) {
                    double radius=size*(1.3+t*.004);
                    strip(far,delta.subtract(right.scale(radius)),delta.add(right.scale(radius)),up.scale(radius),t,4,flash.seed());
                } else CannonEffectRenderer.flare(far,delta,right,up,size,t,flash.seed());
            }
            if(far!=null) buffers.endBatch(SHOTS_RENDER);
        }
        VertexConsumer smoke = null;
        for (var shot : SHOTS) {
            long age = now - shot.received;
            if (shot.tracerStart == null || age < 18 || age >= shot.smokeMillis || !event.getFrustum().isVisible(
                    new AABB(shot.tracerStart, shot.tracerStart.add(shot.smokeAxis.scale(5 * shot.smokeScale)))
                            .inflate(4 * shot.smokeScale))) continue;
            if (smoke == null) smoke = buffers.getBuffer(SMOKE_RENDER);
            renderSmoke(smoke, shot, age, camera, right, up);
        }
        if (smoke != null) buffers.endBatch(SMOKE_RENDER);

        VertexConsumer out = null;
        // Clip the moving ribbon against the view sphere. The vanilla far plane can be much closer.
        for (var it = TRACES.iterator(); it.hasNext();) {
            var trace = it.next();
            var profile = trace.profile();
            double age = now - trace.start();
            double speed = profile.tracerSpeed();
            double flight = trace.length() / speed;
            if (age >= flight + TRACE_FADE_MS) { it.remove(); continue; }
            var origin = trace.origin().subtract(camera);
            double center = -origin.dot(trace.axis());
            double halfSq = 600 * 600 - origin.lengthSqr() + center * center;
            if (halfSq <= 0) continue;
            double half = Math.sqrt(halfSq);
            double head = Math.min(trace.length(), (age + 8) * speed);
            double rear = Math.max(Math.max(0, head - profile.tracerLength()), center - half);
            double front = Math.min(head, center + half);
            if (front <= rear) continue;
            var a = origin.add(trace.axis().scale(rear));
            var b = origin.add(trace.axis().scale(front));
            var side = billboardSide(trace.axis(), a.lerp(b, .5), right);
            double width = Math.max(.12, b.length() * .003) * Math.sqrt(profile.tracerWidthScale());
            int fade = (int) (255 * Math.clamp((age - flight) / TRACE_FADE_MS, 0, 1));
            if (out == null) out = buffers.getBuffer(SHOTS_RENDER);
            strip(out, a, b, side.scale(width), fade, 2, 0);
        }
        for (var shot : SHOTS) {
            long age = now - shot.received;
            var endpoint = shot.round.endpoint();
            if (shot.tracerStart != null && age >= Math.max(shot.flashMillis, shot.tracerDuration() + TRACE_FADE_MS)) continue;
            var muzzle = shot.tracerStart;
            var axis = shot.smokeAxis;
            if (muzzle == null || age < shot.flashMillis) {
                muzzle = shot.round.muzzle();
                axis = Vec3.atLowerCornerOf(shot.round.facing().getNormal());
                if (shot.anchor == null && endpoint.distanceToSqr(muzzle) > 1e-6)
                    axis = endpoint.subtract(muzzle).normalize();
                var hull = VehicleRenderFrame.attachedHull(shot.anchor, shot.generation, event.getRenderTick());
                if (hull != null) {
                    var pose = hull.transform();
                    muzzle = pose.toWorld(shot.round.localMuzzle());
                    axis = VehicleRenderFrame.direction(pose, axis);
                }
                // The flash follows the barrel. The tracer's starting point is fixed once it leaves.
                if (shot.tracerStart == null) {
                    shot.tracerStart = muzzle;
                    shot.smokeAxis = axis;
                    shot.tracerLength = muzzle.distanceTo(endpoint);
                }
            }
            double length = shot.tracerLength;
            double flightMs = length / shot.tracerSpeed;
            if (age >= Math.max(shot.flashMillis, flightMs + TRACE_FADE_MS)) continue;
            if (age < shot.flashMillis && event.getFrustum().isVisible(new AABB(muzzle, muzzle).inflate(5 * shot.flashScale))) {
                if (out == null) out = buffers.getBuffer(SHOTS_RENDER);
                var flash = muzzle.subtract(camera).add(axis.scale(.14));
                int flashAge = (int) (255 * age / shot.flashMillis);
                double size = shot.flashScale * (1.25 + .62 * (1 - Math.exp(-age / 30.0)));
                strip(out, flash.subtract(right.scale(size)), flash.add(right.scale(size)), up.scale(size),
                        flashAge, 0, shot.seed);
                CannonEffectRenderer.flare(out,flash,right,up,shot.flashScale*2.65,flashAge,shot.seed);
                var side = billboardSide(axis, flash, right);
                strip(out, flash.subtract(axis.scale(size * .23)), flash.add(axis.scale(size * 2.35)), side.scale(size),
                        flashAge, 1, shot.seed);
                if (shot.profile.caliber() >= 300) {
                    var blast = flash.add(axis.scale(.35 * size));
                    double radius = size * (1.05 + .5 * flashAge / 255.);
                    strip(out, blast.subtract(right.scale(radius)), blast.add(right.scale(radius)), up.scale(radius),
                            flashAge, 4, shot.seed);
                }
                if (shot.profile.vented()) {
                    strip(out, flash.subtract(side.scale(size * .90)), flash.add(side.scale(size * .90)),
                            up.scale(size * .40), flashAge, 1, (shot.seed + 37) & 255);
                }
            }
            if (length < .08 || age >= flightMs + TRACE_FADE_MS) continue;
            double front = Math.min(length, (age + 8) * shot.tracerSpeed);
            double rear = Math.max(0, front - shot.tracerTrail);
            var startWorld = shot.tracerStart.lerp(endpoint, rear / length);
            var endWorld = shot.tracerStart.lerp(endpoint, front / length);
            var end = endWorld.subtract(camera);
            double width = Math.clamp(.10 + .0019 * end.length(), .10, .38) * shot.tracerWidth;
            if (end.lengthSqr() > 600 * 600) continue;
            if (out == null) out = buffers.getBuffer(SHOTS_RENDER);
            var start = startWorld.subtract(camera);
            var side = billboardSide(end.subtract(start).normalize(), start.lerp(end, .5), right);
            int fade = (int) (255 * Math.clamp((age - flightMs) / TRACE_FADE_MS, 0, 1));
            strip(out, start, end, side.scale(width), fade, 2, shot.seed);
        }
        if (out != null) buffers.endBatch(SHOTS_RENDER);
    }

    private static void renderSmoke(VertexConsumer out, Shot shot, long age, Vec3 camera, Vec3 right, Vec3 up) {
        double seconds = age / 1000.0;
        double burst = 1 - Math.exp(-seconds * 13);
        int smokeAge = (int) (age * 255 / shot.smokeMillis);
        var origin = shot.tracerStart.subtract(camera);
        var side = new Vec3(-shot.smokeAxis.z, 0, shot.smokeAxis.x).normalize();
        int puffs = shot.profile.smokePuffs();
        for (int puff = puffs - 1; puff >= 0; puff--) {
            double along = puff / (double) (puffs - 1);
            double drift = Math.sin(shot.seed + puff * 2.4) * along;
            double radius = shot.smokeScale * (.21 + (.86 - .28 * along) * burst + .38 * seconds);
            var center = origin.add(shot.smokeAxis.scale(((.45 + 2.65 * along) * burst + .32 * seconds) * shot.smokeScale))
                    .add(side.scale(drift * shot.smokeScale * .72 * burst))
                    .add(0, (.13 + .52 * along) * burst + .54 * seconds, 0);
            strip(out, center.subtract(right.scale(radius)), center.add(right.scale(radius)), up.scale(radius),
                    smokeAge, 3, (shot.seed + 97 * puff) & 255);
        }
    }

    private static Vec3 billboardSide(Vec3 axis, Vec3 cameraRelative, Vec3 right) {
        var side = cameraRelative.cross(axis);
        return side.lengthSqr() < .00001 ? right : side.normalize();
    }

}
