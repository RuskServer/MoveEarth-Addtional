package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.ruskserver.moveearth_addtional.flight.WingBlock;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static com.ruskserver.moveearth_addtional.client.flight.effects.FlightExhaustRenderer.vertex;

public final class PressureEffects {
    private static final SoundEvent BOOM = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"pressure_wave"));
    private static final LinkedHashMap<BlockPos, Track> tracks = new LinkedHashMap<>(32,.75f,true);
    private static final ArrayDeque<Wave> waves = new ArrayDeque<>();
    private static final Vec3 UP = new Vec3(0,1,0);
    private static ClientLevel world;

    private record Wave(Vec3 center, Vec3 direction, double radius, long start) {}
    private static final class Track {
        int generation = -1;
        long seen;
        Vec3 previous, local, velocity = Vec3.ZERO;
        double radius, speed;
        PressureGate gate = new PressureGate();
        Object layout;
        Vec3 left, right;

        // Cache actual wing extremities once per immutable Lunar layout.
        void wings(LunarClient.RenderedHull hull) {
            if (layout == hull.blocks()) return;
            layout = hull.blocks();
            left = right = null;
            double span = 0;
            for (var entry : hull.blocks().entrySet()) {
                var state = entry.getValue();
                if (!(state.getBlock() instanceof WingBlock)) continue;
                var axis = Vec3.atLowerCornerOf(WingBlock.normal(state).getNormal())
                        .cross(Vec3.atLowerCornerOf(WingBlock.forward(state).getNormal()));
                var point = Vec3.atCenterOf(entry.getKey());
                double side = point.subtract(local).dot(axis);
                if (Math.abs(side) > span) {
                    span = Math.abs(side);
                    left = axis;
                }
            }
            if (left == null) return;
            var axis = left;
            left = null;
            double min = 0, max = 0;
            for (var entry : hull.blocks().entrySet()) {
                if (!(entry.getValue().getBlock() instanceof WingBlock)) continue;
                var point = Vec3.atCenterOf(entry.getKey());
                double side = point.subtract(local).dot(axis);
                if (side < min) { min = side; left = point.subtract(axis.scale(.5)); }
                if (side > max) { max = side; right = point.add(axis.scale(.5)); }
            }
        }
    }

    static void level(ClientLevel next) {
        if (world == next) return;
        world = next;
        tracks.clear();
        waves.clear();
    }

    static boolean empty() { return waves.isEmpty() && tracks.isEmpty(); }

    public static float strength(double speed) {
        return (float)Math.clamp((speed-24)/16,0,1);
    }

    static void track(ClientLevel level, BlockPos anchor, int generation) {
        level(level);
        var t = tracks.get(anchor);
        if (t == null || generation >= 0 && t.generation >= 0 && t.generation != generation) {
            if (tracks.size() >= 32) tracks.pollFirstEntry();
            tracks.put(anchor,t = new Track());
        }
        if (generation >= 0) t.generation = generation;
        t.seen = level.getGameTime();
    }

    public static void tick(ClientLevel level, BlockPos cockpit, double pilotSpeed) {
        level(level);
        long now = level.getGameTime();
        waves.removeIf(w -> now < w.start || now-w.start > 25);
        var own = cockpit == null ? null : LunarClient.renderFrame(cockpit,1)
                .map(LunarClient.RenderFrame::backingOrigin).orElse(null);
        if (own != null) track(level,own,-1);
        tracks.entrySet().removeIf(e -> now-e.getValue().seen > 24 || now < e.getValue().seen);
        for (var e : tracks.entrySet()) {
            var t = e.getValue();
            var frame = LunarClient.renderFrame(e.getKey(),1).orElse(null);
            if (frame == null) { t.previous = null; continue; }
            var b = frame.localBounds();
            var local = b.getCenter();
            var point = frame.transform().toWorld(local);
            var prev = t.previous;
            t.previous = point;
            t.radius = Math.clamp(Math.min(Math.max(b.getXsize(),b.getZsize()),b.getSize())*.6,2,22);
            if (prev == null || !local.equals(t.local) || point.distanceToSqr(prev)>100) {
                t.local = local;
                t.velocity = Vec3.ZERO;
                t.speed = 0;
                t.gate = new PressureGate();
                continue;
            }
            t.velocity = t.velocity.lerp(point.subtract(prev).scale(20),.28);
            t.speed = e.getKey().equals(own) ? pilotSpeed : t.velocity.length();
            if (t.gate.sample(t.speed) && t.velocity.lengthSqr()>1)
                emit(point,t.velocity.normalize(),t.radius);
        }
    }

    public static void blast(ClientLevel level, Vec3 center, double power) {
        if (level == null || !Double.isFinite(power) || !Double.isFinite(center.lengthSqr())) return;
        level(level);
        emit(center,null,Math.clamp(power*2.5,12,48));
    }

    private static void emit(Vec3 point, Vec3 direction, double radius) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.distanceToSqr(point)>192*192) return;
        long now = world.getGameTime();
        for (var w : waves)
            if ((direction==null)==(w.direction==null) && now-w.start<=3 && point.distanceToSqr(w.center)<25) return;
        if (waves.size() >= 16) waves.removeFirst();
        waves.add(new Wave(point,direction,radius,now));
        world.playLocalSound(point.x,point.y,point.z,BOOM,SoundSource.BLOCKS,
                direction==null?.68f:1f,direction==null?.82f:1f,false);
    }

    static void draw(VertexConsumer out, Matrix4f m, Vec3 camera, double time, int tick, ParticleStatus setting) {
        int steps = setting==ParticleStatus.ALL ? 48 : 24;
        for (var w : waves) {
            var origin = w.center.subtract(camera);
            boolean blast = w.direction == null;
            var axis = blast ? origin.normalize() : w.direction;
            if (axis.lengthSqr()<.5) axis = UP;
            for (int i=0;i<2;i++) {
                double f = (time-w.start-2.4*i)/22;
                if (f<0 || f>=1) continue;
                double r = w.radius*(blast ? .09+1.35*f-.44*f*f : .8+3.1*f);
                var p = blast ? origin : origin.subtract(axis.scale(f*w.radius*1.5));
                band(out,m,p,blast && i==1 ? UP : axis,r,r*1.19,0,
                        (1-f)*(1-f)*(i==0?1:.55),steps);
            }
        }
        int count=0;
        for (var e : tracks.reversed().entrySet()) {
            var t=e.getValue();
            if (t.previous==null || t.speed<=24 || t.previous.distanceToSqr(camera)>128*128
                    || t.velocity.lengthSqr()<1) continue;
            var hull=VehicleRenderFrame.rendered(e.getKey(),tick);
            if (hull==null || t.generation>=0 && hull.generation()!=t.generation) continue;
            var pose=hull.transform();
            var p=pose.toWorld(t.local).subtract(camera);
            var axis=t.velocity.normalize();
            double a=strength(t.speed);
            double cone=a*a*(.21+.79*Math.clamp((46-t.speed)/6,0,1));
            if (cone>.01) band(out,m,p.add(axis.scale(t.radius*.83)),axis,t.radius*.25,t.radius*1.18,
                    t.radius*1.35,cone*.68,steps);
            t.wings(hull);
            for (int i=0;i<2;i++) {
                var tip = i==0?t.left:t.right;
                if (tip==null) continue;
                var start=pose.toWorld(tip).subtract(camera);
                var side=start.cross(axis).normalize().scale(.12+.23*a);
                var end=start.subtract(axis.scale(2+a*12));
                int color=((int)(a*155)<<24)|0xbcecff;
                vertex(out,m,start.subtract(side),52,0,color);
                vertex(out,m,start.add(side),52,1,color);
                vertex(out,m,end.add(side),53,1,0xbcecff);
                vertex(out,m,end.subtract(side),53,0,0xbcecff);
            }
            if (++count==8) break;
        }
    }

    private static void band(VertexConsumer out, Matrix4f m, Vec3 p, Vec3 axis, double inner,
                             double outer, double depth, double alpha, int steps) {
        var u=axis.cross(Math.abs(axis.y)>.95 ? new Vec3(1,0,0) : UP).normalize();
        var v=axis.cross(u);
        var back=p.subtract(axis.scale(depth));
        var a=p.add(u.scale(inner));
        var b=back.add(u.scale(outer));
        int color=((int)(alpha*255)<<24)|0xc5edff;
        for (int i=1;i<=steps;i++) {
            double angle=i*Math.PI*2/steps;
            var ray=u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
            var c=p.add(ray.scale(inner));
            var d=back.add(ray.scale(outer));
            float s=64+(i-1)*8f/steps, end=64+i*8f/steps;
            vertex(out,m,a,s,0,color);
            vertex(out,m,b,s,1,color);
            vertex(out,m,d,end,1,color);
            vertex(out,m,c,end,0,color);
            a=c; b=d;
        }
    }
}
