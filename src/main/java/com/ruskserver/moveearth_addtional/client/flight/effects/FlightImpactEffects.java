package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.moveearth_addtional.ModSounds;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets.HitEffect;
import com.ruskserver.moveearth_addtional.flight.ImpactVisual;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.ArrayDeque;

import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.SHOTS_RENDER;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.SMOKE_RENDER;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.asVec;
import static com.ruskserver.moveearth_addtional.client.flight.effects.CannonEffectRenderer.strip;

public final class FlightImpactEffects {
    private static final int MAX_BURSTS = 64;
    private static final int DUST_KIND = 5;
    private static final int FLASH_KIND = 7;
    private static final int DARK_DUST_KIND = 8;

    private static final ArrayDeque<Burst> BURSTS = new ArrayDeque<>();
    private static ClientLevel activeLevel;

    private static final class Burst {
        final CannonEffectPackets.CannonImpact packet;
        final BlockState state;
        final long start;
        final int seed, flashMillis, dustMillis, dustPuffs;
        final double flashRadius, dustRadius, force;
        Vec3 origin, normal, tangent, bitangent;

        Burst(CannonEffectPackets.CannonImpact packet, long time, int seed) {
            this.packet = packet;
            this.state = Block.stateById(packet.stateId());
            this.start = time + packet.delayMillis();
            this.seed = seed;
            var visual=ImpactVisual.of(packet.effect(),packet.caliber(),packet.broken(),packet.reach()/16.,packet.machinery());
            force = packet.power() / 255.0;
            flashRadius = visual.flash();
            flashMillis = visual.flashMillis();
            dustRadius = visual.dust();
            dustMillis = visual.dustMillis();
            dustPuffs = visual.puffs();
        }

        void startAt(Vec3 origin, Vec3 normal) {
            this.origin = origin;
            this.normal = normal;
            tangent = normal.cross(Math.abs(normal.y) > .90 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            bitangent = normal.cross(tangent);
        }
    }

    private FlightImpactEffects() {}

    public static void spawn(CannonEffectPackets.CannonImpacts packet) {
        changeLevel(Minecraft.getInstance().level);
        if (activeLevel == null || !activeLevel.dimension().location().equals(packet.dimension())) return;
        long time = Util.getMillis();
        for (var hit : packet.impacts()) {
            var face = hit.face();
            if (!Double.isFinite(hit.position().lengthSqr()) || !Double.isFinite(face.point().lengthSqr())
                    || !(Math.abs(hit.normal().lengthSqr() - 1) < .02)
                    || face.point().distanceToSqr(Vec3.atCenterOf(face.cell())) > .76
                    || hit.caliber() < 20 || hit.caliber() > 460 || hit.delayMillis() > 700) continue;
            if (BURSTS.size() >= MAX_BURSTS) BURSTS.removeFirst();
            BURSTS.addLast(new Burst(hit, time, activeLevel.random.nextInt(256)));
        }
    }

    static void changeLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CannonImpactMarks.clear();
        BURSTS.clear();
    }

    static boolean active() {
        return activeLevel != null && (!BURSTS.isEmpty() || CannonImpactMarks.active());
    }

    static void render(RenderLevelStageEvent event, boolean shaderReady) {
        var minecraft = Minecraft.getInstance();
        var camera = event.getCamera().getPosition();
        var rotation = event.getCamera().rotation();
        var right = asVec(rotation.transform(new Vector3f(1, 0, 0)));
        var up = asVec(rotation.transform(new Vector3f(0, 1, 0)));
        long time = Util.getMillis();
        var settings = minecraft.options.particles().get();
        int fragments = settings == ParticleStatus.MINIMAL ? 1 : settings == ParticleStatus.DECREASED ? 2 : 3;
        BURSTS.removeIf(burst -> time - burst.start >= burst.dustMillis);

        int fragmentBudget = 72;
        int soundBudget = 6;
        for (var burst : BURSTS) {
            if (time < burst.start) continue;
            boolean started = burst.origin != null;
            if (started && burst.packet.face().anchor()==null) continue;
            var impact = burst.packet;
            var face = impact.face();
            var hull = VehicleRenderFrame.attachedHull(face.anchor(), face.generation(), event.getRenderTick());
            var position = impact.position();
            var normal = impact.normal();
            if (hull != null) {
                var transform = hull.transform();
                position = transform.toWorld(face.point());
                normal = VehicleRenderFrame.direction(transform, Vec3.atLowerCornerOf(face.face().getNormal()));
            }
            if (started && hull==null) continue;
            burst.startAt(position, normal);
            if (started) continue;
            if (impact.effect()==HitEffect.BLAST && time-burst.start < 250
                    && (impact.caliber() >= 150 || impact.broken() >= 12 || burst.flashRadius >= 5))
                PressureEffects.blast(activeLevel, position, Math.max(6, burst.flashRadius*1.6));
            if (soundBudget > 0 && time - burst.start < 250 && camera.distanceToSqr(position) < 64 * 64) {
                float pitch = (float) (1.02 - burst.force * .22 + activeLevel.random.nextDouble() * .04 - .02);
                if (impact.effect()!=HitEffect.DEFLECT && impact.effect()!=HitEffect.ENTITY)
                    activeLevel.playLocalSound(position.x, position.y, position.z, shellImpact(impact.caliber()),
                        SoundSource.BLOCKS, (float) (.70 + burst.force * 1.25), pitch, false);
                if (!burst.state.isAir()) {
                    activeLevel.playLocalSound(position.x, position.y, position.z,
                            impact.broken()>0 ? burst.state.getSoundType().getBreakSound() : burst.state.getSoundType().getHitSound(), SoundSource.BLOCKS,
                            (float) (.28 + burst.force * .30), 1.0F, false);
                }
                soundBudget--;
            }
            if (impact.canLeaveMark() && !burst.state.isAir()) {
                double radius = .092 + .30 * (impact.caliber() - 20) / 440.0 + .029 * burst.force;
                CannonImpactMarks.add(face, burst.state, radius, burst.seed, burst.start);
            }
            if (camera.distanceToSqr(position) < 56 * 56 && time - burst.start < 250 && fragmentBudget > 0) {
                int count = Math.min(fragmentBudget, (int) ((5 + 15 * burst.force + 2 * burst.flashRadius) * fragments / 3));
                if (impact.broken()==0) count=Math.min(count,3);
                fragmentBudget -= count;
                emitFragments(burst, count, !shaderReady);
            }
        }

        CannonImpactMarks.expire(activeLevel, time);
        if (!shaderReady) return;
        var buffers = minecraft.renderBuffers().bufferSource();
        CannonImpactMarks.render(activeLevel, event, buffers, camera, time);

        VertexConsumer dust = null;
        for (var burst : BURSTS) {
            if (!visible(event, burst, camera)) continue;
            if (dust == null) dust = buffers.getBuffer(SMOKE_RENDER);
            renderDust(dust, burst, time - burst.start, camera, right, up, fragments);
        }
        if (dust != null) buffers.endBatch(SMOKE_RENDER);

        VertexConsumer flash = null;
        for (var burst : BURSTS) {
            long age = time - burst.start;
            if (age >= 460 || !visible(event, burst, camera)) continue;
            if (flash == null) flash = buffers.getBuffer(SHOTS_RENDER);
            if (age < burst.flashMillis) {
                var center = burst.origin.add(burst.normal.scale(.14 + .25 * burst.flashRadius)).subtract(camera);
                double normalizedAge = age / (double) burst.flashMillis;
                double size = burst.flashRadius * (.84 + .42 * normalizedAge);
                int packedAge = (int) (255 * normalizedAge);
                CannonEffectRenderer.flare(flash,center,right,up,burst.flashRadius*1.65,packedAge,burst.seed);
                strip(flash, center.subtract(right.scale(size)), center.add(right.scale(size)),
                        up.scale(size), packedAge, FLASH_KIND, burst.seed);
            }
            if (age<340 && (burst.packet.effect()==HitEffect.BLAST || burst.packet.effect()==HitEffect.SURFACE)) {
                double t=age/340.;
                double r=burst.flashRadius*(.5+1.45*Math.sqrt(t));
                var center=burst.origin.subtract(camera).add(burst.normal.scale(.10));
                strip(flash,center.subtract(right.scale(r)),center.add(right.scale(r)),up.scale(r),
                        (int)(255*t),10,burst.seed);
            }
            if (burst.packet.machinery() && age>=140 && age<420) {
                double t=(age-140)/280.;
                double r=.85+.34*burst.flashRadius;
                var center=burst.origin.subtract(camera).add(burst.normal.scale(.25)).add(0,t*r*.6,0);
                strip(flash,center.subtract(right.scale(r)),center.add(right.scale(r)),up.scale(r),
                        (int)(255*t),FLASH_KIND,burst.seed);
            }
            renderSparks(flash, burst, age, camera, right, fragments);
        }
        if (flash != null) buffers.endBatch(SHOTS_RENDER);
    }

    private static SoundEvent shellImpact(int caliber) {
        if (caliber >= 250) return ModSounds.SHELL_IMPACT_HEAVY.get();
        return ModSounds.SHELL_IMPACT_MEDIUM.get();
    }

    private static boolean visible(RenderLevelStageEvent event, Burst burst, Vec3 camera) {
        if (burst.origin == null || camera.distanceToSqr(burst.origin) > 128 * 128) return false;
        var radius = Math.max(burst.flashRadius * 2, burst.dustRadius * 3);
        return event.getFrustum().isVisible(new AABB(burst.origin, burst.origin).inflate(radius));
    }

    private static void emitFragments(Burst burst, int count, boolean fallback) {
        var random = activeLevel.random;
        var start = burst.origin.add(burst.normal.scale(.06));
        if (!burst.state.isAir()) {
            var chip = new BlockParticleOption(ParticleTypes.BLOCK, burst.state);
            for (int i = 0; i < count; i++) {
                var velocity = burst.tangent.scale(random.nextGaussian() * .23)
                        .add(burst.bitangent.scale(random.nextGaussian() * .23))
                        .add(burst.normal.scale(.12 + random.nextDouble() * .44))
                        .scale(.64 + 1.85 * burst.force);
                activeLevel.addParticle(chip, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z);
            }
        }
        if (!fallback) return;
        if (burst.flashRadius > 1) activeLevel.addParticle(ParticleTypes.FLASH, start.x, start.y, start.z, 0, 0, 0);
        for (int i = 0; i < burst.dustPuffs; i++) {
            var velocity = burst.normal.scale(.05 + random.nextDouble() * .10)
                    .add(random.nextGaussian() * .07, .07, random.nextGaussian() * .07);
            activeLevel.addParticle(ParticleTypes.LARGE_SMOKE, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z);
        }
    }

    private static void renderDust(VertexConsumer out, Burst burst, long age, Vec3 camera, Vec3 right, Vec3 up,
                                   int detail) {
        double seconds = age / 1000.0;
        double expand = 1 - Math.exp(-seconds * 5.2);
        int packedAge = (int) (age * 255 / burst.dustMillis);
        int count = Math.max(2, (burst.dustPuffs * detail + 2) / 3);
        var base = burst.origin.subtract(camera);
        for (int index = count - 1; index >= 0; index--) {
            double angle = burst.seed * .051 + index * 2.39996;
            double scatter = burst.dustRadius * expand * (.62 + (index % 3) * .20);
            double radius = burst.dustRadius * (.29 + .53 * expand + .19 * seconds) * (1 - index * .032);
            var center = base.add(burst.normal.scale(.09 + (.31 + .15 * (index % 3)) * burst.dustRadius * expand))
                    .add(burst.tangent.scale(Math.cos(angle) * scatter))
                    .add(burst.bitangent.scale(Math.sin(angle) * scatter))
                    .add(0, seconds * (.29 + .51 * burst.force), 0);
            boolean smoke=burst.packet.machinery() || burst.packet.broken()>=12 || burst.packet.effect()==HitEffect.BLAST;
            int kind = smoke && index % 3 != 0 ? DARK_DUST_KIND : DUST_KIND;
            strip(out, center.subtract(right.scale(radius)), center.add(right.scale(radius)),
                    up.scale(radius), packedAge, kind, (burst.seed + 37 * index) & 255);
        }
    }

    private static void renderSparks(VertexConsumer out, Burst burst, long age, Vec3 camera, Vec3 right, int detail) {
        if (burst.packet.effect()==HitEffect.ENTITY) return;
        boolean pierce=burst.packet.effect()==HitEffect.PIERCE;
        boolean deflect=burst.packet.effect()==HitEffect.DEFLECT;
        int count = (3 + (int) (10 * burst.force) + (deflect || pierce ? 7 : 0)) * detail / 3;
        double seconds = age / 1000.0;
        var base = burst.origin.add(burst.normal.scale(.055)).subtract(camera);
        for (int index = 0; index < count; index++) {
            int seed = (burst.seed + 73 * index) & 255;
            int life = burst.flashMillis + 35 + seed % 53;
            if (age >= life) continue;
            double angle = burst.seed * .036 + index * 2.39996;
            double speed = CannonEffectRenderer.VISUAL_SCALE * (4.5 + 5 * burst.force) * (.70 + seed / 255.0);
            var direction = burst.tangent.scale(Math.cos(angle)).add(burst.bitangent.scale(Math.sin(angle)))
                    .add(burst.normal.scale(.37 + seed / 512.0));
            if (pierce) direction=direction.scale(.32).add(burst.normal.scale(1.1));
            if (deflect) speed*=.55;
            var front = base.add(direction.scale(speed * seconds)).add(0, -4.9 * seconds * seconds, 0);
            var back = front.subtract(direction.scale(Math.min(speed * seconds, .14 + speed * .038)));
            var side = front.cross(direction);
            side = side.lengthSqr() < .00001 ? right : side.normalize();
            strip(out, back, front, side.scale((.023 + .028 * burst.force) * CannonEffectRenderer.VISUAL_SCALE),
                    (int) (255 * age / life), 2, seed);
        }
    }

}
