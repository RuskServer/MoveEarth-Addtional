package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.flight.HandlingControls.Beam;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid="moveearth_addtional",value=Dist.CLIENT)
public final class TractorRenderer {
    private record Link(Beam beam,long start,long last) {}
    private static final Map<BlockPos,Link> links=new HashMap<>();
    private static ClientLevel level;

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        links.clear();
        level=null;
    }

    public static void update(Beam beam) {
        var current=Minecraft.getInstance().level;
        if (current==null) return;
        if (level!=current) {
            links.clear();
            level=current;
        }
        long now=level.getGameTime();
        var prev=links.get(beam.emitter());
        long start=prev!=null && prev.beam.equals(beam) && now-prev.last<=12?prev.start:now;
        links.put(beam.emitter(),new Link(beam,start,now));
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || links.isEmpty()) return;
        var game=Minecraft.getInstance();
        if (game.level!=level) { links.clear(); level=null; return; }
        long now=level.getGameTime();
        links.values().removeIf(l->now-l.last>12 || now<l.last);
        var buffers=game.renderBuffers().bufferSource();
        var type=RenderType.lightning();
        var matrix=event.getPoseStack().last().pose();
        var camera=event.getCamera().getPosition();
        float partial=event.getCamera().getPartialTickTime();
        int drawn=0;
        for (var link:links.values()) {
            var b=link.beam;
            var a=LunarClient.renderFrame(b.emitter(),partial).orElse(null);
            var c=LunarClient.renderFrame(b.marker(),partial).orElse(null);
            if (a==null || c==null) continue;
            Vec3 face=Vec3.atLowerCornerOf(b.face().getNormal());
            Vec3 start=VehicleRenderFrame.center(a, b.emitter(), face.scale(.5)).subtract(camera);
            Vec3 end=VehicleRenderFrame.center(c, b.marker(), new Vec3(0, .5, 1)).subtract(camera);
            Vec3 delta=end.subtract(start);
            if (delta.lengthSqr()<.01 || delta.lengthSqr()>80*80) continue;
            var out=buffers.getBuffer(type);
            double age=now-link.start+partial;
            double gather=Math.max(0,1-age/15);
            if (gather>0) {
                Vec3 axis=VehicleRenderFrame.direction(a.transform(), face);
                double depth=Math.min(48,delta.length());
                tube(out,matrix,start,axis.scale(depth),.24,depth*2/3*gather,12);
            }
            tube(out,matrix,start,delta,.17,.67,27);
            tube(out,matrix,start,delta,.035,.07,115);
            for (int i=0;i<4;i++) {
                double t=1-(age/26+i*.25)%1;
                tube(out,matrix,start.add(delta.scale(t)),delta.normalize().scale(.055),.21+.5*t,.21+.5*t,150);
            }
            if (++drawn>=64) break;
        }
        if (drawn>0) buffers.endBatch(type);
    }

    private static void tube(VertexConsumer out,Matrix4f matrix,Vec3 start,Vec3 delta,double r,double R,int alpha) {
        Vec3 n=delta.normalize();
        Vec3 x=n.cross(Math.abs(n.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 y=n.cross(x), prev=x, end=start.add(delta);
        for (int i=1;i<=16;i++) {
            double angle=i*Math.PI/8;
            Vec3 next=x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
            vertex(out,matrix,start.add(prev.scale(r)),alpha);
            vertex(out,matrix,start.add(next.scale(r)),alpha);
            vertex(out,matrix,end.add(next.scale(R)),alpha);
            vertex(out,matrix,end.add(prev.scale(R)),alpha);
            prev=next;
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f matrix,Vec3 p,int alpha) {
        out.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(68,219,255,alpha);
    }
}
