package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.flight.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;

@EventBusSubscriber(modid="moveearth_addtional",value=Dist.CLIENT)
public final class BraceRenderer {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            "moveearth_addtional", "textures/block/brace_white.png");
    private static BraceSync.View view;
    public static void receive(BraceSync.View update) { view=update; }
    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut e) { view=null; lamps.clear(); }

    private static Brace target(Minecraft mc, float partial) {
        if (view==null || view.start()==null || mc.player==null || mc.level==null
                || !mc.level.dimension().location().equals(view.dimension())
                || !(mc.player.getMainHandItem().getItem() instanceof BraceItem item) || item.steel!=view.steel()) return null;
        var eye=mc.player.getEyePosition(partial);
        var look=mc.player.getViewVector(partial);
        double reach=mc.player.blockInteractionRange();
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK)
            reach=Math.min(reach,eye.distanceTo(hit.getLocation())+.04);
        var aimed=LunarClient.targetedBackingBlock().orElse(null);
        if (aimed!=null) {
            var frame=LunarClient.renderFrame(aimed.getBlockPos(),partial).orElse(null);
            if (frame!=null) reach=Math.min(reach,eye.distanceTo(frame.transform().toWorld(
                    aimed.getLocation().subtract(Vec3.atLowerCornerOf(frame.backingOrigin()))))+.04);
        }
        var mounting=LunarClient.renderFrame(view.start().pos(),partial).orElse(null);
        Brace result=null;
        for (var beam:view.links()) {
            if (beam.branch() || beam.a().pos().distSqr(view.start().pos())>27*27) continue;
            var frame=LunarClient.renderFrame(beam.a().pos(),partial).orElse(null);
            if ((mounting==null)!=(frame==null) || frame!=null && !mounting.backingOrigin().equals(frame.backingOrigin())) continue;
            var a=beam.a().visual();
            var b=beam.b().visual();
            if (frame!=null) {
                var origin=Vec3.atLowerCornerOf(frame.backingOrigin());
                a=frame.transform().toWorld(a.subtract(origin));
                b=frame.transform().toWorld(b.subtract(origin));
            }
            int step=Brace.aim(eye,look,reach,a,b);
            if (step<0) continue;
            result=beam.join(view.start(),item.steel,step);
            reach=a.lerp(b,result.fraction()).subtract(eye).dot(look);
        }
        return result;
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGH)
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND) return;
        var mc=Minecraft.getInstance();
        var joint=target(mc,mc.gameRenderer.getMainCamera().getPartialTickTime());
        if (joint==null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new BraceSync.Join(joint.b().pos(),joint.far().pos(),joint.step()));
    }

    @SubscribeEvent static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || view==null) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || !mc.level.dimension().location().equals(view.dimension())) return;
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.entitySolid(WHITE);
        var pose=e.getPoseStack().last();
        var draw=new Draw(buffers.getBuffer(type),pose.pose(),pose,e.getCamera().getPosition(),
                e.getCamera().getPartialTickTime(),mc.level,e.getRenderTick());
        for (var b:view.links()) draw.brace(b,0);
        buffers.endBatch(type);
        if (view.start()!=null && mc.player.getMainHandItem().getItem() instanceof BraceItem item && item.steel==view.steel()) {
            var b=target(mc,e.getCamera().getPartialTickTime());
            if (b==null) {
                var hit=LunarClient.targetedBackingBlock().orElse(mc.hitResult instanceof BlockHitResult h?h:null);
                if (hit!=null && hit.getType()==HitResult.Type.BLOCK)
                    b=new Brace(view.start(),BraceItem.anchor(hit.getBlockPos(),hit.getDirection(),hit.getLocation()),item.steel);
            }
            if (b!=null) {
                if (b.length()>=1.25 && b.length()<32) {
                    boolean ok=b.fits();
                    if (b.branch()) {
                        for (var other : view.links()) {
                            if (other.branch() && other.b().equals(b.b()) && other.far().equals(b.far())
                                    && (other.a().pos().equals(b.a().pos()) || other.visualTip().distanceToSqr(b.visualTip())<.32*.32)) {
                                ok=false;
                                break;
                            }
                        }
                    }
                    var preview=RenderType.debugQuads();
                    new Draw(buffers.getBuffer(preview),pose.pose(),pose,e.getCamera().getPosition(),
                            e.getCamera().getPartialTickTime(),mc.level,e.getRenderTick()).brace(b,ok?0x8446ffbc:0x84ff5843);
                    buffers.endBatch(preview);
                }
            }
        }
    }

    private record Lamp(BlockPos local,int brightness) {}
    private record Lamps(java.lang.ref.WeakReference<Map<BlockPos,BlockState>> layout,List<Lamp> lights) {}
    private static final Map<BlockPos,Lamps> lamps=new LinkedHashMap<>();

    // Backing chunks are not lit in the visible world. Cache hull emitters until the layout changes.
    private static List<Lamp> lights(BlockPos origin, LunarClient.RenderedHull hull) {
        if (hull==null) return List.of();
        var cached=lamps.get(origin);
        if (cached!=null && cached.layout.get()==hull.blocks()) return cached.lights;
        var list=new ArrayList<Lamp>();
        hull.blocks().forEach((p,state)->{
            int light=state.getLightEmission();
            if (light>0) list.add(new Lamp(p,light));
        });
        if (lamps.size()>=128) lamps.remove(lamps.keySet().iterator().next());
        lamps.put(origin,new Lamps(new java.lang.ref.WeakReference<>(hull.blocks()),list));
        return list;
    }

    private record Draw(VertexConsumer out, Matrix4f matrix, PoseStack.Pose normal, Vec3 camera, float partial,
                        ClientLevel level,int tick) {
        // Sample along the actual span. Both flanges, the web and the feet reuse the same samples.
        private int[] lighting(Vec3 start,Vec3 delta,Vec3 localStart,Vec3 localDelta,List<Lamp> emitters) {
            int segments=(int)Math.ceil(delta.length());
            int[] samples=new int[segments+1];
            var cell=new BlockPos.MutableBlockPos();
            for(int i=0;i<=segments;i++) {
                double t=(double)i/segments;
                cell.set(start.x+delta.x*t,start.y+delta.y*t,start.z+delta.z*t);
                int light=LevelRenderer.getLightColor(level,cell);
                if (!emitters.isEmpty()) {
                    int block=LightTexture.block(light);
                    cell.set(localStart.x+localDelta.x*t,localStart.y+localDelta.y*t,localStart.z+localDelta.z*t);
                    for(var lamp:emitters) block=Math.max(block,lamp.brightness-cell.distManhattan(lamp.local));
                    light=LightTexture.pack(block,LightTexture.sky(light));
                }
                samples[i]=light;
            }
            return samples;
        }
        void brace(Brace b,int tint) {
            var frame=LunarClient.renderFrame(b.a().pos(),partial).orElse(null);
            // Visual hinge only. Keep the server's structural pivots and span limits unchanged.
            final double rise = 2.75;
            Vec3 a=b.a().point().add(b.a().normal().scale(rise/16));
            Vec3 d=b.visualTip().subtract(a);
            if (d.lengthSqr() < 1e-8) return;
            Vec3 na=b.a().normal(), nb=b.branch()?b.far().visual().subtract(b.b().visual()).normalize():b.b().normal();
            Vec3 localStart=a, localDelta=d;
            List<Lamp> emitters=List.of();
            if (frame!=null) {
                var hull=VehicleRenderFrame.rendered(frame.backingOrigin(), tick);
                var t=hull==null?frame.transform():hull.transform();
                localStart=a.subtract(Vec3.atLowerCornerOf(frame.backingOrigin()));
                if (tint==0) emitters=lights(frame.backingOrigin(),hull);
                a=t.toWorld(localStart);
                d=VehicleRenderFrame.direction(t, d);
                na=VehicleRenderFrame.direction(t, na);
                nb=VehicleRenderFrame.direction(t, nb);
            }
            if (a.distanceToSqr(camera)>144*144) return;
            int[] light=tint==0?lighting(a,d,localStart,localDelta,emitters):null;
            a=a.subtract(camera);
            Vec3 x=d.normalize(), y=side(x,na,nb);
            var beam=new Part(a,x,y,x.cross(y),tint,light,d.length()*16,0);
            double len=d.length()*16;
            boolean metal=b.steel();
            final double f=.68;
            if (metal) {
                beam.box(len/2,0,0,len-12*f,1.6*f,3*f,0x435761);
                for(int i:new int[]{-1,1}) beam.box(len/2,0,i*1.65*f,len-12*f,3.6*f,.75*f,0x60727a);
                if(len>30) {
                    beam.box(len/2,0,0,1.4*f,3.9*f,4.4*f,0x435761);
                    beam.box(len/2,0,0,.8*f,4.2*f,.8*f,0xd49560);
                }
            } else {
                beam.box(len/2,0,0,len-5*f,3.8*f,4*f,0xa46431);
                beam.box(len/2,0,1.65*f,len-6*f,3.9*f,.65*f,0xc48749);
                if(len>26) beam.box(len*.43,0,-.55*f,5*f,3.9*f,.45*f,0x784421);
            }
            for (int j=0;j<2;j++) {
                if (j==1 && b.branch()) {
                    var pin=side(nb,x,y);
                    var collar=new Part(a.add(d),nb,pin.cross(nb),pin,tint,light,0,1);
                    collar.box(0,0,0,5.7,5.4,5.4,0x24323f);
                    collar.box(0,0,0,3.9,5.9,5.9,0x647985);
                    collar.box(0,0,0,2.9,2.9,6.4,0x273743);
                    collar.box(0,0,0,1.65,1.65,6.9,0xe39c57);
                    beam.box(len-2.5,0,0,2.9,3.6,3.6,0x435761);
                    beam.box(len-3.7,0,0,.75,3.9,3.9,0xb66332);
                    continue;
                }
                Vec3 n=j==0?na:nb, p=j==0?a:a.add(d);
                Vec3 axis=side(x,n,y.cross(x));
                var shoe=new Part(p,axis.cross(n),axis,n,tint,light,0,j);
                shoe.box(0,0,.5-rise,6,6,1,metal?0x24323f:0x462818);
                shoe.box(0,0,1.43-rise,4.2,5.1,.88,metal?0x60727a:0xa46431);
                for(int i:new int[]{-1,1}) {
                    shoe.box(0,i*3*f,-f,5*f,1.5*f,3*f,metal?0x435761:0x784421);
                    shoe.box(0,i*3*f,f,3*f,1.5*f,f,metal?0x60727a:0xc48749);
                    for(int k:new int[]{-1,1}) shoe.box(k*2.3,i*3*f,1.25-rise,.8*f,.8*f,.55,metal?0xe39c57:0x997040);
                }
                shoe.box(0,0,0,2.5*f,8.3*f,2.5*f,metal?0x121c27:0x462818);
                shoe.box(0,0,0,1.65*f,8.8*f,1.65*f,metal?0xf3c36a:0xedb96e);
                double q=(1-2*j)*f;
                double h=j*len;
                beam.box(h+q,0,0,4*f,4*f,3.5*f,metal?0x24323f:0x784421);
                if(metal) {
                    beam.box(h+4.6*q,0,0,4.5*f,4.6*f,4.6*f,0x435761);
                    beam.box(h+3*q,0,0,f,4.8*f,4.8*f,0x60727a);
                    beam.box(h+6*q,0,0,1.35*f,5*f,5*f,0xb66332);
                    beam.box(h+6.64*q,0,0,.28*f,5.1*f,5.1*f,0xe39c57);
                    beam.box(h+7.5*q,0,0,1.3*f,4.45*f,4.45*f,0x24323f);
                } else {
                    for(int i=0;i<3;i++) {
                        double r=(4.45+(i%2)*.27)*f;
                        beam.box(h+q*(3.1+i*.72),0,0,.715*f,r,r,i%2==0?0x997040:0xd4a663);
                    }
                }
            }
        }
        private Vec3 side(Vec3 x, Vec3 n, Vec3 fallback) {
            var v=x.cross(n);
            if(v.lengthSqr()<1e-6) v=x.cross(fallback);
            if(v.lengthSqr()<1e-6) v=x.cross(Math.abs(x.y)<.8?new Vec3(0,1,0):new Vec3(1,0,0));
            return v.normalize();
        }
        private class Part {
            final Matrix4f m;
            final int tint;
            final int[] light;
            final double span;
            final int end;
            final Vec3 xAxis,yAxis,zAxis;
            Part(Vec3 p,Vec3 x,Vec3 y,Vec3 z,int tint,int[] light,double span,int end) {
                this.light=light;
                this.span=span;
                this.end=end;
                xAxis=x; yAxis=y; zAxis=z;
                m=new Matrix4f(matrix).translate((float)p.x,(float)p.y,(float)p.z).scale(.0625f)
                        .mul(new Matrix4f((float)x.x,(float)x.y,(float)x.z,0,(float)y.x,(float)y.y,(float)y.z,0,
                                (float)z.x,(float)z.y,(float)z.z,0,0,0,0,1));
                this.tint=tint;
            }
            void box(double x,double y,double z,double l,double w,double h,int color) {
                int pieces=light==null || span==0 ? 1 : (int)Math.ceil(l/16);
                float b=(float)(y-w/2),c=(float)(z-h/2),e=(float)(y+w/2),f=(float)(z+h/2);
                for(int part=0;part<pieces;part++) {
                    float a=(float)(x-l/2+l*part/pieces),d=(float)(x-l/2+l*(part+1)/pieces);
                    int left=sample(a),right=sample(d);
                    for(int i=0;i<6;i++) {
                        if ((i==4 && part!=0) || (i==5 && part+1!=pieces)) continue;
                        Vec3 n=i<2?zAxis:i<4?yAxis:xAxis;
                        float sign=(i&1)==0?-1:1;
                        float nx=sign*(float)n.x,ny=sign*(float)n.y,nz=sign*(float)n.z;
                        for(int v:FACES[i]) {
                            var vertex=out.addVertex(m,(v&1)==0?a:d,(v&2)==0?b:e,(v&4)==0?c:f);
                            if (tint!=0) vertex.setColor(tint);
                            else vertex.setColor(0xff000000|color).setUv(.5f,.5f)
                                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight((v&1)==0?left:right)
                                    .setNormal(normal,nx,ny,nz);
                        }
                    }
                }
            }
            private int sample(double x) {
                if(light==null) return 0;
                double t=span==0?end:Math.clamp(x/span,0,1);
                return light[(int)Math.round(t*(light.length-1))];
            }
        }
    }
    private static final int[][] FACES={{0,2,3,1},{4,5,7,6},{0,1,5,4},{3,2,6,7},{2,0,4,6},{1,3,7,5}};
}
