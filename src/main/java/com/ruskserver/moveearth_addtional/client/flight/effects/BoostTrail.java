package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static com.ruskserver.moveearth_addtional.client.flight.effects.FlightExhaustRenderer.vertex;

/** A moving head follows the rendered nozzle. Older knots stay in world space. */
final class BoostTrail {
    private static final LinkedHashSet<BoostTrail> active = new LinkedHashSet<>();
    private static int limit;
    private record Knot(Vec3 point, double time, double width, int color) {}
    private final ArrayDeque<Knot> knots = new ArrayDeque<>();
    private Knot head;
    private int life;

    static void clear() { active.clear(); }
    static boolean empty() { return active.isEmpty(); }

    static void begin(double now, ParticleStatus setting) {
        limit = switch (setting) {
            case MINIMAL -> 0;
            case DECREASED -> 32;
            default -> 96;
        };
        active.removeIf(t -> now < t.head.time || now - t.head.time >= t.life);
        while (active.size() > limit) active.removeFirst();
    }

    void sample(Vec3 point, double time, double width, int color, boolean rocket) {
        if (!active.contains(this)) {
            if (active.size() >= limit) return;
            knots.clear();
            head = null;
            active.add(this);
        }
        life = rocket ? 14 : 10;
        if (head != null) {
            if (time < head.time || time-head.time > 2.5 || head.point.distanceToSqr(point) > 24*24) {
                knots.clear();
            } else if ((long)time != (long)head.time) {
                knots.addFirst(head);
            }
        }
        head = new Knot(point,time,width,color);
        while (!knots.isEmpty() && time-knots.getLast().time >= life) knots.removeLast();
    }

    static void draw(VertexConsumer out, Matrix4f matrix, Vec3 camera, double now) {
        for (var trail : active) trail.ribbon(out,matrix,camera,now);
    }

    private void ribbon(VertexConsumer out, Matrix4f matrix, Vec3 camera, double now) {
        Vec3 a = head.point.subtract(camera);
        if (a.lengthSqr() > 128*128) return;
        Vec3 previousSide = null, left = null, right = null;
        int tint = faded(head,now);
        for (var knot : knots) {
            Vec3 b = knot.point.subtract(camera);
            if (a.distanceToSqr(b) < .0025) continue;
            Vec3 side = a.cross(b).normalize();
            if (side.lengthSqr() < .5) continue;
            if (previousSide == null) {
                var offset = side.scale(head.width);
                left = a.subtract(offset);
                right = a.add(offset);
            } else if (side.dot(previousSide) < 0) side = side.scale(-1);
            double remaining = Math.clamp(1-(now-knot.time)/life,0,1);
            Vec3 offset = side.scale(knot.width * (.22+.78*remaining));
            Vec3 nextLeft = b.subtract(offset), nextRight = b.add(offset);
            int next = faded(knot,now);
            vertex(out,matrix,left,52,0,tint);
            vertex(out,matrix,right,52,1,tint);
            vertex(out,matrix,nextRight,53,1,next);
            vertex(out,matrix,nextLeft,53,0,next);
            if (remaining == 0) break;
            left = nextLeft;
            right = nextRight;
            tint = next;
            previousSide = side;
            a = b;
        }
    }

    private int faded(Knot knot,double now) {
        double f = Math.clamp(1-(now-knot.time)/life,0,1);
        return (knot.color & 0xffffff) | ((int)((knot.color >>> 24)*f*f) << 24);
    }
}
