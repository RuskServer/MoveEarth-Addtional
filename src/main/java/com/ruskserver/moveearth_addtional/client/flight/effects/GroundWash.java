package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.client.ParticleStatus;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Random;

/** Only the contact point follows the nozzle. Ejected dust stays in world space. */
final class GroundWash {
    private GroundWash() {}
    static final int MAX_PUFFS=256, MAX_PROBES=64, MAX_EMISSIONS=48;
    private static final ArrayDeque<Puff> puffs=new ArrayDeque<>();
    private static final Random random=new Random();
    private static long tick=Long.MIN_VALUE;
    private static int probes, emissions;
    private record Puff(Vec3 origin, double x, double z, double born, double life, double size,
                        double strength, double seed, int color, boolean grain) {}

    static final class Contact {
        long sampled=Long.MIN_VALUE;
        Vec3 point;
        int color;
        double intensity;
    }

    static void clear() {
        puffs.clear();
        tick=Long.MIN_VALUE;
    }

    static void begin(long now) {
        if(tick==now) return;
        tick=now;
        probes=emissions=0;
        puffs.removeIf(p->now-p.born>=p.life);
    }

    static boolean empty() { return puffs.isEmpty(); }

    static double strength(double power,double downward,double range,double distance) {
        if(range<=0 || distance<0 || downward<=.15) return 0;
        return Math.clamp(power*1.5,0,1)*Math.clamp((downward-.15)*1.5,0,1)
                *Math.clamp((range-distance)/(.3*range),0,1);
    }

    static void sample(ClientLevel level,Contact c,Vec3 nozzle,Vec3 axis,double length,double power,
                       double radius,double cameraDistance) {
        if(c.sampled==tick) return;
        if(c.sampled<tick-2) c.point=null;
        if(probes>=MAX_PROBES) return;
        probes++;
        c.sampled=tick;
        c.point=null;
        var hit=level.clip(new ClipContext(nozzle,nozzle.add(axis.scale(length)),ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY,Minecraft.getInstance().player));
        if(hit.getType()!=HitResult.Type.BLOCK || hit.getDirection()!=Direction.UP || hit.isInside()) return;
        var pos=hit.getBlockPos();
        if(!level.hasChunkAt(pos)) return;
        double force=strength(power,-axis.y,length,nozzle.distanceTo(hit.getLocation()))
                *Math.clamp((56-cameraDistance)/12,0,1);
        if(force<.025) return;
        c.point=hit.getLocation().add(0,.025,0);
        c.intensity=force;
        var state=level.getBlockState(pos);
        var map=state.getMapColor(level,pos);
        boolean water=state.getFluidState().is(FluidTags.WATER) && !state.isSolidRender(level,pos);
        if(state.getFluidState().is(FluidTags.LAVA)) { c.point=null; return; }
        c.color=water ? 0xc1e5fa : map==MapColor.SNOW ? 0xeef6ff : map==MapColor.SAND ? 0xe4c38b
                : map==MapColor.GRASS || map==MapColor.DIRT ? 0xc39868 : 0xaaa39b;
        var setting=Minecraft.getInstance().options.particles().get();
        if(setting==ParticleStatus.MINIMAL) return;
        int count=setting==ParticleStatus.DECREASED ? 2 : radius>.8 ? 6 : 3;
        double offset=random.nextDouble()*Math.PI*2;
        for(int i=0;i<count && emissions<MAX_EMISSIONS;i++) {
            double a=offset+i*Math.PI*2/count;
            boolean grain=!water && i==count-1 && count>2;
            double life=grain ? 9+random.nextInt(6) : 23+random.nextInt(19);
            double size=(.56+.6*radius)*(.76+.4*random.nextDouble());
            double drift=.62*size*(.5+.5*force);
            if(puffs.size()>=MAX_PUFFS) puffs.removeFirst();
            puffs.addLast(new Puff(c.point,Math.cos(a)*drift+axis.x*.63,Math.sin(a)*drift+axis.z*.63,
                    tick,life,size,force,random.nextDouble(),c.color,grain));
            emissions++;
        }
    }

    static void draw(VertexConsumer out,Matrix4f pose,Vec3 camera,Vec3 right,Vec3 up,double time) {
        for(var p:puffs) {
            double age=(time-p.born)/p.life;
            if(age<=0 || age>=1) continue;
            double distance=p.grain ? 1+5*age : 1+7*(1-Math.exp(-age*3.6));
            double rise=p.grain ? 3.6*age*(1-age) : (.22+.81*p.seed)*Math.min(1,age*2.3);
            Vec3 center=p.origin.add(p.x*distance,.055+rise*p.size,p.z*distance).subtract(camera);
            double distanceToEye=center.length();
            double visibility=Math.clamp((60-distanceToEye)/12,0,1)
                    *Math.clamp((distanceToEye-1)/3,0,1);
            // Thin only the foreground wash that would obscure its own source.
            double eyeX=camera.x-p.origin.x, eyeZ=camera.z-p.origin.z;
            if(!p.grain && p.x*eyeX+p.z*eyeZ>0) {
                double lateral=Math.abs(p.x*eyeZ-p.z*eyeX)*distance/Math.max(.01,Math.sqrt(eyeX*eyeX+eyeZ*eyeZ));
                visibility*=.13+.87*Math.clamp((lateral-.55*p.size)/(2.1*p.size),0,1);
            }
            double alpha=visibility*p.strength*Math.min(1,age*12)*Math.min(1,(1-age)*1.65);
            if(alpha<.018) continue;
            double w=p.grain ? .025+p.seed*.026 : p.size*(.48+1.5*age);
            double h=p.grain ? w : w*(.28+.31*p.seed);
            int color=(int)(alpha*(p.grain?240:82))<<24 | p.color;
            // UV bands distinguish the textureless dust and grain passes from the jet.
            float u=p.grain ? 40 : 2+2*(int)(p.seed*16);
            Vec3 dx=right.scale(w), dy=up.scale(h);
            FlightExhaustRenderer.vertex(out,pose,center.subtract(dx).add(dy),u,0,color);
            FlightExhaustRenderer.vertex(out,pose,center.add(dx).add(dy),u+1,0,color);
            FlightExhaustRenderer.vertex(out,pose,center.add(dx).subtract(dy),u+1,1,color);
            FlightExhaustRenderer.vertex(out,pose,center.subtract(dx).subtract(dy),u,1,color);
        }
    }
}
