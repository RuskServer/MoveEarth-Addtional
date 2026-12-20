package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoutingPackets.Umbilical;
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
public final class ServiceHoses {
    private record Link(Umbilical hose,long last) {}
    private static final Map<BlockPos,Link> links=new HashMap<>();
    private static ClientLevel level;

    public static void receive(Umbilical hose) {
        var world=Minecraft.getInstance().level;
        if(world==null) return;
        if(world!=level) { links.clear(); level=world; }
        links.put(hose.from(),new Link(hose,world.getGameTime()));
    }
    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        links.clear();
        level=null;
    }

    private static Vec3 point(BlockPos p,Vec3 offset,float partial) {
        var frame=LunarClient.renderFrame(p,partial).orElse(null);
        return frame==null ? p.getCenter().add(offset)
                : VehicleRenderFrame.center(frame, p, offset);
    }
    @SubscribeEvent static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || links.isEmpty()) return;
        var game=Minecraft.getInstance();
        if(game.level!=level) { links.clear(); level=null; return; }
        long now=level.getGameTime();
        links.values().removeIf(l->now-l.last>10 || now<l.last);
        if(links.isEmpty()) return;
        var buffers=game.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var matrix=event.getPoseStack().last().pose();
        var camera=event.getCamera().getPosition();
        float partial=event.getCamera().getPartialTickTime();
        for(var link:links.values()) {
            var h=link.hose;
            var f=Vec3.atLowerCornerOf(h.outlet().getNormal());
            var g=Vec3.atLowerCornerOf(h.inlet().getNormal());
            var a=point(h.from(),f.scale(.50).add(0,.24,0),partial).subtract(camera);
            var b=point(h.to(),g.scale(.48),partial).subtract(camera);
            var c=point(h.from(),f.scale(1.32).add(0,.24,0),partial).subtract(camera);
            var d=point(h.to(),g.scale(1.50),partial).subtract(camera);
            if(h.player()>=0) {
                var entity=level.getEntity(h.player());
                if(entity==null) continue;
                b=entity.getPosition(partial).add(0,1.07,0).add(entity.getViewVector(partial).scale(.52)).subtract(camera);
                d=b.add(0,-.6,0);
            }
            if(a.distanceToSqr(b)>27*27) continue;
            var out=buffers.getBuffer(type);
            if(h.player()<0) {
                Vec3 axis=d.subtract(b).normalize();
                coupling(out,matrix,b,axis,h);
                b=b.add(axis.scale(.40));
            }
            tube(out,matrix,a,c,d,b,h);
        }
        buffers.endBatch(type);
    }
    private static final double[] DEPTH={0,.085,.085,.132,.132,.227,.227,.27,.27,.395};
    private static final double[] RADIUS={.232,.232,.21,.21,.178,.178,.147,.147,.117,.117};
    private static void coupling(VertexConsumer out,Matrix4f m,Vec3 p,Vec3 axis,Umbilical h) {
        var side=axis.cross(Math.abs(axis.y)<.95?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
        var up=axis.cross(side);
        var prev=new Vec3[8];
        var next=new Vec3[8];
        for(int i=0;i<DEPTH.length;i++) {
            var center=p.add(axis.scale(DEPTH[i]));
            for(int j=0;j<8;j++) {
                double angle=(j+.5)*Math.PI/4;
                next[j]=center.add(side.scale(RADIUS[i]*Math.cos(angle))).add(up.scale(RADIUS[i]*Math.sin(angle)));
            }
            int col=switch(i) {
                case 1,2 -> 0x586779;
                case 3,4 -> h.power()?0xffb321:0x309fdd;
                case 7,8 -> 0xb0c4d6;
                default -> 0x303e4e;
            };
            if(i>0) for(int j=0;j<8;j++) {
                int k=(j+1)%8;
                double light=.74+.26*(next[j].y-center.y)/RADIUS[i];
                vertex(out,m,prev[j],col,light);
                vertex(out,m,next[j],col,light);
                vertex(out,m,next[k],col,light);
                vertex(out,m,prev[k],col,light);
            }
            var temp=prev;
            prev=next;
            next=temp;
        }
    }
    private static void tube(VertexConsumer out,Matrix4f mat,Vec3 a,Vec3 c,Vec3 d,Vec3 b,Umbilical h) {
        double sag=Math.min(1.8,a.distanceTo(b)*.13);
        Vec3[] prev=null;
        Vec3 side=null;
        for(int i=0;i<=24;i++) {
            double t=i/24.,s=1-t;
            var p=a.scale(s*s*s).add(c.scale(3*s*s*t)).add(d.scale(3*s*t*t)).add(b.scale(t*t*t)).add(0,-16*s*s*t*t*sag,0);
            var tangent=c.subtract(a).scale(3*s*s).add(d.subtract(c).scale(6*s*t)).add(b.subtract(d).scale(3*t*t))
                    .add(0,-32*s*t*(s-t)*sag,0).normalize();
            if(side==null || Math.abs(tangent.dot(side))>.99)
                side=Math.abs(tangent.y)<.95?new Vec3(0,1,0):new Vec3(1,0,0);
            var up=tangent.cross(side).normalize();
            side=up.cross(tangent);
            int edge=Math.min(i,24-i);
            double r=edge<=1?.106:h.power()?.071:.085;
            var ring=new Vec3[8];
            for(int j=0;j<8;j++) {
                double angle=j*Math.PI/4;
                ring[j]=p.add(side.scale(r*Math.cos(angle))).add(up.scale(r*Math.sin(angle)));
            }
            if(prev!=null) for(int j=0;j<8;j++) {
                int k=(j+1)%8;
                int col=i==1 || i==24?0xb7bcc2:i==2 || i==23 ? h.open()?0x4cd785:h.power()?0xefa433:0x439cda:0x343944;
                double light=.73+.27*(ring[j].y-p.y)/r;
                vertex(out,mat,prev[j],col,light);
                vertex(out,mat,ring[j],col,light);
                vertex(out,mat,ring[k],col,light);
                vertex(out,mat,prev[k],col,light);
            }
            prev=ring;
        }
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int col,double l) {
        out.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor((int)((col>>16)*l),(int)(((col>>8)&255)*l),(int)((col&255)*l),255);
    }
}
