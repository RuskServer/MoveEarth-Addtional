package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Detached world-space puffs. Only the emitter moves with the hull. */
final class ExhaustTrail {
    private record Puff(Vec3 origin,Vec3 axis,double born,double size,double strength,int seed){}
    private static final ArrayDeque<Puff> puffs=new ArrayDeque<>();
    private static long tick=Long.MIN_VALUE;
    private static int budget;
    private static final int LIFE=28;

    static void clear(){puffs.clear();tick=Long.MIN_VALUE;}
    static boolean empty(){return puffs.isEmpty();}
    static void begin(long now,ParticleStatus setting){
        if(now==tick)return;
        if(now<tick || setting==ParticleStatus.MINIMAL)puffs.clear();
        tick=now;
        budget=switch(setting){case MINIMAL->0;case DECREASED->6;default->16;};
        while(!empty() && now-puffs.peekFirst().born>LIFE)puffs.removeFirst();
    }

    final BoostTrail glow = new BoostTrail();
    private long emitted=Long.MIN_VALUE;
    void emit(Vec3 nozzle,Vec3 axis,double length,double size,double strength,double time,int seed){
        if(budget==0 || emitted==tick || strength<.08 || ((tick+seed)&1)!=0)return;
        emitted=tick;
        budget--;
        if(puffs.size()>=256)puffs.removeFirst();
        puffs.addLast(new Puff(nozzle.add(axis.scale(length*.73)),axis,time,size,strength,(int)(tick+seed)&15));
    }

    static void sprite(VertexConsumer out,Matrix4f pose,Vec3 p,Vec3 right,Vec3 up,double size,float u,int color){
        Vec3 dx=right.scale(size),dy=up.scale(size);
        FlightExhaustRenderer.vertex(out,pose,p.subtract(dx).add(dy),u,0,color);
        FlightExhaustRenderer.vertex(out,pose,p.add(dx).add(dy),u+1,0,color);
        FlightExhaustRenderer.vertex(out,pose,p.add(dx).subtract(dy),u+1,1,color);
        FlightExhaustRenderer.vertex(out,pose,p.subtract(dx).subtract(dy),u,1,color);
    }

    static void draw(VertexConsumer out,Matrix4f pose,Vec3 camera,Vec3 right,Vec3 up,double time){
        for(var puff:puffs){
            double t=(time-puff.born)/LIFE;
            if(t<=0 || t>=1)continue;
            Vec3 p=puff.origin.subtract(camera).add(puff.axis.scale(3.8*(1-Math.exp(-3*t))))
                    .add(0,t*t*(.75+.04*puff.seed),0);
            double dist=p.length();
            double fade=Math.clamp((dist-1)/3,0,1)*Math.clamp((84-dist)/16,0,1);
            int alpha=(int)(145*puff.strength*fade*Math.min(1,t*9)*(1-t)*(1-t));
            if(alpha<3)continue;
            sprite(out,pose,p,right,up,puff.size*(.66+1.76*t),2+2*puff.seed,alpha<<24|0xe5eff7);
        }
    }
}
