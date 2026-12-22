package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.*;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.ruskserver.moveearth_addtional.flight.AviationLightBlock;
import com.ruskserver.moveearth_addtional.flight.AviationLights;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT)
public final class AviationLightRenderer implements BlockEntityRenderer<AviationLightBlock.Lamp> {
    private static final RenderType GLOW=RenderType.create("aviation_flare",DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,4096,false,false,RenderType.CompositeState.builder()
            .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new RenderStateShard.TextureStateShard(ResourceLocation.fromNamespaceAndPath(
                    Moveearth_addtional.MODID,"textures/effect/aviation_flare.png"),false,false))
            .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE).setCullState(RenderStateShard.NO_CULL)
            .createCompositeState(false));

    private record Source(Vec3 point,Vec3 normal,AviationLights.Kind kind) {}
    private record Reference(Map<BlockPos,BlockState> layout, Direction front) {}
    private static final Map<BlockPos,Reference> fronts=new HashMap<>();
    private static final Set<BlockPos> seen=new HashSet<>();
    private static final List<Source> lights=new ArrayList<>();

    @EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.AVIATION_LIGHT.get(),c -> new AviationLightRenderer());
        }
        @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> LunarClient.registerBlockTransform(ModBlocks.AVIATION_LIGHT.get(),
                    (pose,origin,generation,cell,state,layout) -> {
                        if (!state.getValue(AviationLightBlock.ON)) return;
                        var ref=fronts.get(origin);
                        if (ref==null || ref.layout!=layout) {
                            var front=layout.entrySet().stream().filter(e -> e.getValue().is(ModBlocks.SHIP_COCKPIT.get()))
                                    .min(Map.Entry.comparingByKey()).map(e -> e.getValue().getValue(BlockStateProperties.FACING))
                                    .orElse(null);
                            ref=new Reference(layout,front);
                            fronts.put(origin,ref);
                        }
                        seen.add(origin);
                        var hull=VehicleRenderFrame.attachedHull(origin,generation,renderTick);
                        if (hull==null) return;
                        var face=state.getValue(BlockStateProperties.FACING);
                        var n=Vec3.atLowerCornerOf(face.getNormal());
                        lights.add(new Source(hull.transform().toWorld(Vec3.atCenterOf(cell).subtract(n.scale(.115))),
                                VehicleRenderFrame.direction(hull.transform(),n),kind(state,ref.front)));
                    }));
        }
    }
    private static int renderTick;
    private static AviationLights.Kind kind(BlockState state,Direction front) {
        return AviationLights.resolve(AviationLights.Kind.values()[state.getValue(AviationLightBlock.MODE)],
                state.getValue(BlockStateProperties.FACING),front);
    }
    @Override public int getViewDistance() { return 256; }
    @Override public void render(AviationLightBlock.Lamp lamp,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=lamp.getBlockState();
        if (!(state.getBlock() instanceof AviationLightBlock) || !state.getValue(AviationLightBlock.ON) || LunarClient.renderFrame(lamp.getBlockPos(),partial).isPresent()) return;
        var n=Vec3.atLowerCornerOf(state.getValue(BlockStateProperties.FACING).getNormal());
        lights.add(new Source(lamp.getBlockPos().getCenter().subtract(n.scale(.115)),n,kind(state,null)));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        lights.clear(); seen.clear(); fronts.clear();
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST) public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            renderTick=event.getRenderTick();
            seen.clear();
        }
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        fronts.keySet().retainAll(seen);
        if (lights.isEmpty()) return;
        var mc=Minecraft.getInstance();
        var cam=event.getCamera();
        var up=new Vec3(cam.getUpVector());
        var right=new Vec3(cam.getLeftVector()).scale(-1);
        var buffers=mc.renderBuffers().bufferSource();
        var out=buffers.getBuffer(GLOW);
        var matrix=event.getPoseStack().last().pose();
        double time=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var source:lights) {
            var v=source.point.subtract(cam.getPosition());
            double distance=v.length();
            if (distance<.1 || distance>320) continue;
            var towardCamera=v.scale(-1/distance);
            double cosine=towardCamera.dot(source.normal);
            double intensity=source.kind.intensity(time,cosine);
            if (intensity<=.001) continue;
            // On an edge-on dome the visible glass is the rim, not the tip behind it.
            if (cosine<.55) {
                var tangent=towardCamera.subtract(source.normal.scale(cosine));
                double rim=Math.min(1,(.55-cosine)*2);
                v=v.add(tangent.normalize().scale(.21*rim)).subtract(source.normal.scale(.07*rim));
            }
            double radius=(.68+.012*distance)*Math.sqrt(intensity);
            sprite(out,matrix,v,right,up,radius,source.kind.color(),Math.min(1,intensity));
            sprite(out,matrix,v,right,up,radius*.29,0xffffff,Math.min(.86,intensity*.72));
        }
        buffers.endBatch(GLOW);
        lights.clear();
    }
    private static void sprite(VertexConsumer out, Matrix4f matrix,Vec3 v,Vec3 right,Vec3 up,double r,int rgb,double alpha) {
        for (int i=0;i<4;i++) {
            int u=i==1||i==2?1:0, t=i>=2?1:0;
            var p=v.add(right.scale((2*u-1)*r)).add(up.scale((1-2*t)*r));
            out.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setUv(u,t).setColor(rgb|(int)(alpha*255)<<24);
        }
    }
}
