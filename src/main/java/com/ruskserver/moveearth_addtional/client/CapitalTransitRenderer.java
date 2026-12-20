package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import java.io.IOException;
import com.ruskserver.moveearth_addtional.terrain.CapitalTransit;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class CapitalTransitRenderer {
    private static ShaderInstance shader;
    private static final RenderType VORTEX = RenderType.create("moveearth_capital_transit",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 512, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL).createCompositeState(false));

    private CapitalTransitRenderer() {}

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) throws IOException {
            var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "capital_transit");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION_TEX_COLOR),
                    program -> shader = program);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        active.removeIf(fx -> {
            if (fx.level == mc.level && fx.seconds() < CapitalTransit.DURATION_TICKS / 20f) return false;
            mc.getSoundManager().stop(fx.sound);
            return true;
        });
    }

    private static final ArrayList<Effect> active = new ArrayList<>();
    private static final Vec3 UP = new Vec3(0,1,0);

    private record Effect(Level level, CapitalTransit.Cue cue, Vec3 origin, Vec3 delta,
                          long start, SimpleSoundInstance sound, ArrayList<Column> silhouette) {
        float seconds() {
            return (level.getGameTime()-start + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) / 20f;
        }
    }

    public static void play(CapitalTransit.Cue cue) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !cue.dimension().equals(mc.level.dimension().location())) return;
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        var origin = cue.center().getCenter();
        var view = origin.subtract(camera).normalize();
        var delta = cue.preview() ? view.cross(UP).normalize().scale(42).add(0,8,0).add(view.scale(20))
                : new Vec3(82,32,36);
        active.removeIf(old -> {
            if (!(cue.preview() && old.cue.preview()) && !old.origin.equals(origin)) return false;
            mc.getSoundManager().stop(old.sound);
            return true;
        });
        float volume = cue.preview() ? 1 : (float)Math.max(.08, 1-camera.distanceTo(origin)/CapitalTransit.RANGE);
        var sound = new SimpleSoundInstance(CapitalTransit.ID,SoundSource.BLOCKS,volume,1,RandomSource.create(),
                false,0,net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,0,0,0,true);
        active.add(new Effect(mc.level,cue,origin,delta,mc.level.getGameTime(),sound,new ArrayList<>()));
        mc.getSoundManager().play(sound);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (active.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || shader == null) return;
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        var matrix = event.getPoseStack().last().pose();
        for (var fx : active) {
            if (mc.level != fx.level) continue;
            float t = fx.seconds();
            var source = fx.origin.subtract(event.getCamera().getPosition());
            float scale = fx.cue.preview() ? 1f : 2.1f;
            float u = Math.clamp((t-8.45f)/.15f,0f,1f);
            float travel = fx.cue.arrival() ? (1-u)*(1-u) : u*u;
            if (!fx.cue.preview() && !fx.cue.arrival() && t>=7.8f && t<8.45f && fx.silhouette.isEmpty())
                sampleSurface(fx);
            if (travel < 1 && (fx.cue.preview() || (travel>0 && !fx.silhouette.isEmpty()))) {
                var p = source.add(fx.delta.scale(travel));
                var transform = new Matrix4f(matrix).translate((float)p.x,(float)p.y,(float)p.z).scale(1-travel*.86f);
                var mesh = buffers.getBuffer(RenderType.debugQuads());
                if (fx.cue.preview()) island(mesh,transform);
                else for (var c : fx.silhouette) {
                    box(mesh,transform,c.x,c.low,c.z,4,c.high-c.low,0x53627e);
                    box(mesh,transform,c.x,c.high,c.z,4,1,c.color);
                }
                buffers.endBatch(RenderType.debugQuads());
            }
            shader.safeGetUniform("TransitTime").set(t);
            var out = buffers.getBuffer(VORTEX);
            disk(out,matrix,source.add(fx.delta),42*scale,0);
            if (t>7.8f) disk(out,matrix,source,55*scale,255);
            buffers.endBatch(VORTEX);
            if (u>0 && t<9.35f) streaks(buffers,matrix,source,fx.delta,scale,t,u,fx.cue.arrival());
        }
    }

    private static void disk(VertexConsumer out, Matrix4f m, Vec3 p, double radius, int mode) {
        var normal = p.normalize();
        var x = normal.cross(UP);
        if (x.lengthSqr()<.0001) x = new Vec3(1,0,0);
        x = x.normalize().scale(radius);
        var y = x.cross(normal).normalize().scale(radius);
        for (int i=0;i<4;i++) {
            int u = i==1 || i==2 ? 1:0, v = i>=2 ? 1:0;
            var a = p.add(x.scale(2*u-1)).add(y.scale(2*v-1));
            out.addVertex(m,(float)a.x,(float)a.y,(float)a.z).setUv(u,v).setColor(mode,0,0,255);
        }
    }

    private static void streaks(MultiBufferSource.BufferSource buffers,Matrix4f m,Vec3 p,Vec3 delta,
                                float scale,float t,float u,boolean arrival) {
        var out = buffers.getBuffer(RenderType.lightning());
        var side = delta.cross(p).normalize().scale(scale);
        for (int i=0;i<48;i++) {
            double offset = Math.sin(i*31.23)*i*.26;
            var a = p.add(side.scale(offset));
            var b = p.add(delta).add(side.scale(offset*.28));
            var from = arrival ? b:a;
            var to = from.lerp(arrival ? a:b,u);
            var width = side.scale(i==0 ? 2 : .15);
            int alpha = (int)(Math.exp(-5*(t-8.45))*150);
            for (var v : new Vec3[]{from.subtract(width),from.add(width),to.add(width),to.subtract(width)})
                out.addVertex(m,(float)v.x,(float)v.y,(float)v.z).setColor(125,190,255,alpha);
        }
        buffers.endBatch(RenderType.lightning());
    }

    private record Column(int x, int z, int low, int high, int color) {}

    // Capture a coarse silhouette before the flash. Never request a missing chunk.
    private static void sampleSurface(Effect fx) {
        var center = fx.cue.center();
        for (int x=-38;x<40;x+=4) for (int z=-38;z<40;z+=4) {
            var p = center.offset(x,0,z);
            if (!fx.level.hasChunkAt(p)) continue;
            int y = fx.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                    p.getX(),p.getZ())-1;
            int high = y-center.getY();
            if (high < -32 || high > 96) continue;
            var top = p.atY(y);
            var color = fx.level.getBlockState(top).getMapColor(fx.level,top);
            int low = Math.min(high-1, (int)(Math.hypot(x,z)*.65)-27);
            fx.silhouette.add(new Column(x,z,low,high,color.col));
        }
    }

    // Private preview only. No blocks or entities are spawned.
    private static void island(VertexConsumer out, Matrix4f m) {
        for(int x=-10;x<=10;x++) for(int z=-10;z<=10;z++) {
            double r = Math.hypot(x,z);
            if(r>9.5+Math.sin(x*2+z*3)) continue;
            float h = (float)(2+(10-r)*1.5+Math.sin(x*9-z)*1.5);
            box(out,m,x*1.7f,-h,z*1.7f,1.71f,h,0x616176);
            box(out,m,x*1.7f,0,z*1.7f,1.71f,1,0x719453);
            if(r>5 && Math.floorMod(x*7+z*13,17)==0) {
                box(out,m,x*1.7f,1,z*1.7f,.65f,3,0x735142);
                box(out,m,x*1.7f,3,z*1.7f,3,3,0x376641);
            }
        }
        for(int i=-1;i<=1;i++) {
            int height = i==0 ? 10:4;
            box(out,m,i*5,1,0,4,height,0xb4b0a6);
            box(out,m,i*5,height+1,0,5,1,0x525466);
            box(out,m,i*5,height+2,0,3,1,0x476187);
        }
    }

    private static final int[] FACES = {0,4,6,2, 1,3,7,5, 2,6,7,3, 0,2,3,1, 4,5,7,6, 0,1,5,4};
    private static final float[] LIGHT = {.72f,.89f,1,.82f,.65f,.49f};
    private static void box(VertexConsumer out,Matrix4f m,float x,float y,float z,float w,float h,int rgb) {
        for(int i=0;i<FACES.length;i++) {
            int j = FACES[i];
            float l = LIGHT[i/4];
            out.addVertex(m,x+((j&1)-.5f)*w,y+((j>>1)&1)*h,z+((j>>2)-.5f)*w)
                    .setColor((int)((rgb>>16)*l),(int)(((rgb>>8)&255)*l),(int)((rgb&255)*l),255);
        }
    }
}
