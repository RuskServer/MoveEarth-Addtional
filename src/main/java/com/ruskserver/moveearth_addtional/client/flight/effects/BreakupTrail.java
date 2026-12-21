package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.ruskserver.moveearth_addtional.flight.FlightVisualPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Random;

import static com.ruskserver.moveearth_addtional.client.flight.effects.FlightExhaustRenderer.vertex;

/** Short-lived visual state only. Smoke stays in world space after leaving the rotating hull. */
public final class BreakupTrail {
    private static final ArrayDeque<BreakupTrail> parts = new ArrayDeque<>();
    private static final ArrayDeque<Puff> smoke = new ArrayDeque<>();
    private static ClientLevel level;
    private static final int FACE_LIMIT = 384;
    private record Face(Vec3 center, Vec3 normal, double length) {}
    private record Puff(Vec3 position, Vec3 drift, double born, int seed) {}

    private final FlightVisualPackets.Breakup packet;
    private final long born;
    private final ArrayList<Face> faces = new ArrayList<>();
    private Vec3 velocity, center, previous;
    private double sampled;
    private long emitted = -1;
    private int cells;

    private BreakupTrail(FlightVisualPackets.Breakup packet) {
        this.packet = packet;
        velocity = packet.velocity();
        born = level.getGameTime();
    }

    static void changeLevel(ClientLevel next) {
        if (level == next) return;
        parts.clear();
        smoke.clear();
        level = next;
    }

    public static void spawn(FlightVisualPackets.Breakup packet) {
        changeLevel(Minecraft.getInstance().level);
        if (level == null || !level.dimension().location().equals(packet.dimension())
                || !Double.isFinite(packet.rupture().lengthSqr()) || !Double.isFinite(packet.velocity().lengthSqr())) return;
        if (parts.size() >= 16) parts.removeFirst();
        parts.addLast(new BreakupTrail(packet));
    }

    static boolean empty() { return parts.isEmpty() && smoke.isEmpty(); }

    // Uniform reservoir across the exposed surface, independent of block iteration order.
    private void sample(java.util.Map<BlockPos, ?> blocks) {
        faces.clear();
        cells = blocks.size();
        var rng = new Random(packet.generation());
        var sides = Direction.values();
        int seen = 0;
        Vec3 sum = Vec3.ZERO;
        var probe = new BlockPos.MutableBlockPos();
        for (var cell : blocks.keySet()) {
            var p = Vec3.atCenterOf(cell);
            sum = sum.add(p);
            for (var side : sides) {
                if (blocks.containsKey(probe.set(cell).move(side))) continue;
                int index = seen < FACE_LIMIT ? seen : rng.nextInt(seen + 1);
                seen++;
                if (index >= FACE_LIMIT) continue;
                var normal = Vec3.atLowerCornerOf(side.getNormal());
                var face = new Face(p.add(normal.scale(.56)), normal, .65 + rng.nextDouble() * .7);
                if (index == faces.size()) faces.add(face);
                else faces.set(index, face);
            }
        }
        center = sum.scale(1.0 / cells);
        previous = null;
    }

    static void draw(VertexConsumer fire, VertexConsumer vapor, Matrix4f pose, Vec3 camera,
                     Vec3 right, Vec3 up, double time, int renderTick, ParticleStatus setting) {
        parts.removeIf(part -> time - part.born >= 160);
        int budget = switch (setting) { case MINIMAL -> 48; case DECREASED -> 240; default -> 600; };
        for (var part : parts) {
            budget -= part.drawHull(fire, pose, camera, right, up, time, renderTick, budget, setting);
        }
        while (!smoke.isEmpty() && time - smoke.peekFirst().born > 44) smoke.removeFirst();
        for (var puff : smoke) {
            double t = (time - puff.born) / 44;
            if (t < 0 || t >= 1) continue;
            var p = puff.position.subtract(camera).add(puff.drift.scale(1 - Math.exp(-4*t))).add(0, t*t*2, 0);
            if (p.lengthSqr() < 4 || p.lengthSqr() > 192*192) continue;
            int alpha = (int)(225*(1-t)*(1-t));
            int tint = t < .09 ? 0xc64619 : t < .22 ? 0x643427 : 0x302d32;
            ExhaustTrail.sprite(vapor, pose, p, right, up, .62 + 2.7*t, 2+2*puff.seed, alpha<<24 | tint);
            if (t < .52) {
                var ember = p.add(puff.drift.scale(t*2)).add(0,-12*t*t,0);
                ExhaustTrail.sprite(fire, pose, ember, right, up, .16*(1-t), 56, alpha<<24 | 0xff7612);
            }
        }
    }

    private int drawHull(VertexConsumer fire, Matrix4f matrix, Vec3 camera, Vec3 right, Vec3 up,
                         double time, int tick, int budget, ParticleStatus setting) {
        double age = time-born;
        var hull = VehicleRenderFrame.attachedHull(packet.anchor(), packet.generation(), tick);
        if (age < 7 && packet.rupture().distanceToSqr(camera) > 1) {
            double scale = hull == null ? 2 : Math.clamp(Math.sqrt(hull.blocks().size()), 2, 8);
            var flash = packet.rupture().subtract(camera).add(packet.velocity().scale(age*.05));
            ExhaustTrail.sprite(fire, matrix, flash, right, up, scale*(1-age/10), 48,
                    (int)(255*(1-age/7))<<24 | 0xff6815);
        }
        if (hull == null || hull.blocks().isEmpty() || budget <= 0) return 0;
        if (cells != hull.blocks().size()) sample(hull.blocks());
        var transform = hull.transform();
        var point = transform.toWorld(center);
        if (previous != null && time-sampled >= 1) {
            var measured = point.subtract(previous).scale(20/(time-sampled));
            if (time-sampled < 5) velocity = velocity.lerp(measured, .42);
            else velocity = Vec3.ZERO;
        }
        if (previous == null || time-sampled >= 1) {
            previous = point;
            sampled = time;
        }
        double heat = Math.clamp((velocity.length()-3)/24,0,1) * Math.clamp((160-age)/40,0,1);
        double distance = point.distanceTo(camera);
        heat *= Math.clamp((192-distance)/32,0,1);
        if (heat < .025) return 0;
        var wind = velocity.normalize();
        var local = transform.toLocal(transform.origin().add(wind));
        var lateral = right.scale(-wind.dot(up)).add(up.scale(wind.dot(right)));
        lateral = lateral.lengthSqr() < .001 ? right : lateral.normalize();
        int count = 0;
        int puffs = emitted == (long)time || setting == ParticleStatus.MINIMAL ? 0 : setting == ParticleStatus.ALL ? 3 : 1;
        emitted = (long)time;
        int limit = Math.min(budget, setting == ParticleStatus.MINIMAL ? 12 : 120);
        for (var face : faces) {
            double exposure = face.normal.dot(local);
            if (exposure < .12) continue;
            var world = transform.toWorld(face.center);
            var p = world.subtract(camera);
            if (p.lengthSqr() < 2.25) continue;
            double power = heat * Math.sqrt(exposure);
            int color = (int)(power*225)<<24 | (int)(power*255)<<16 | (int)(face.length*175)<<8;
            ExhaustTrail.sprite(fire, matrix, p, right, up, .84, 56, color);
            var end = p.subtract(wind.scale((1.1+heat*4)*face.length));
            var width = lateral.scale(.65);
            vertex(fire,matrix,p.subtract(width),60,0,color);
            vertex(fire,matrix,p.add(width),60,1,color);
            vertex(fire,matrix,end.add(width),61,1,color);
            vertex(fire,matrix,end.subtract(width),61,0,color);
            if (puffs > 0 && power > .15 && (count + emitted)%4 == 0) {
                puffs--;
                if (smoke.size() >= 320) smoke.removeFirst();
                var drift = velocity.scale(.11).add(lateral.scale(4*(face.length-1)));
                smoke.addLast(new Puff(world, drift, time, (int)(emitted+count)&15));
            }
            if (++count >= limit) break;
        }
        return count;
    }
}
