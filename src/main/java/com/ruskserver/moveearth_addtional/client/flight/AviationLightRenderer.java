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
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.math.Axis;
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
    private static final ModelResourceLocation LENS=ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"block/aviation_lens"));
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
    private static final List<Source> moving=new ArrayList<>(), fixed=new ArrayList<>();
    // The outer cap is two model pixels behind the center of the lamp cell.
    private static final double CAP = 2.0 / 16;

    @EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
            event.register(LENS);
        }
        @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.AVIATION_LIGHT.get(),c -> new AviationLightRenderer());
        }
        @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> LunarClient.registerBlockTransform(ModBlocks.AVIATION_LIGHT.get(),
                    (pose,origin,generation,cell,state,layout) -> {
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
                        var resolved=kind(state,ref.front);
                        lens(pose,Minecraft.getInstance().renderBuffers().bufferSource(),state,resolved);
                        if (!state.getValue(AviationLightBlock.ON)) return;
                        var n=Vec3.atLowerCornerOf(face.getNormal());
                        moving.add(new Source(hull.transform().toWorld(Vec3.atCenterOf(cell).subtract(n.scale(CAP))),
                                VehicleRenderFrame.direction(hull.transform(),n),resolved));
                    }));
        }
    }
    private static int renderTick;
    private static double time;

    // Both the Lunar block transform and the terrain BER supply the actual block-local pose.
    private static void lens(PoseStack pose,MultiBufferSource buffers,BlockState state,AviationLights.Kind kind) {
        var mc=Minecraft.getInstance();
        var face=state.getValue(BlockStateProperties.FACING);
        float brightness=(float)kind.lensBrightness(time,state.getValue(AviationLightBlock.ON));
        int color=kind.color();
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if (face.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(face==Direction.UP?90:-90));
        else pose.mulPose(Axis.YP.rotationDegrees(180-face.toYRot()));
        pose.translate(-.5,-.5,-.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                state,mc.getModelManager().getModel(LENS),brightness*((color>>16)&255)/255f,
                brightness*((color>>8)&255)/255f,brightness*(color&255)/255f,
                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static AviationLights.Kind kind(BlockState state,Direction front) {
        return AviationLights.resolve(AviationLights.Kind.values()[state.getValue(AviationLightBlock.MODE)],
                state.getValue(BlockStateProperties.FACING),front);
    }
    @Override public int getViewDistance() { return 256; }
    @Override public void render(AviationLightBlock.Lamp lamp,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=lamp.getBlockState();
        if (!(state.getBlock() instanceof AviationLightBlock) || LunarClient.renderFrame(lamp.getBlockPos(),partial).isPresent()) return;
        var resolved=kind(state,null);
        lens(pose,buffers,state,resolved);
        if (!state.getValue(AviationLightBlock.ON)) return;
        var n=Vec3.atLowerCornerOf(state.getValue(BlockStateProperties.FACING).getNormal());
        fixed.add(new Source(lamp.getBlockPos().getCenter().subtract(n.scale(CAP)),n,resolved));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        moving.clear(); fixed.clear(); seen.clear(); fronts.clear();
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void begin(RenderLevelStageEvent event) {
        if (!VehicleRenderFrame.overlayPass(event)) return;
        renderTick=event.getRenderTick();
        time=Minecraft.getInstance().level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        moving.clear();
        fixed.clear();
        seen.clear();
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOW)
    public static void draw(RenderLevelStageEvent event) {
        if (VehicleRenderFrame.overlayPass(event)) {
            fronts.keySet().retainAll(seen);
            drawLights(event,moving);
        } else if (event.getStage()==RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            drawLights(event,fixed);
        }
    }

    private static void drawLights(RenderLevelStageEvent event,List<Source> lights) {
        if (lights.isEmpty()) return;
        var mc=Minecraft.getInstance();
        var cam=event.getCamera();
        var up=new Vec3(cam.getUpVector());
        var right=new Vec3(cam.getLeftVector()).scale(-1);
        var buffers=mc.renderBuffers().bufferSource();
        var out=buffers.getBuffer(GLOW);
        var matrix=event.getPoseStack().last().pose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
        for (var source:lights) {
            var v=source.point.subtract(cam.getPosition());
            double distance=v.length();
            if (distance<.1 || distance>320) continue;
            var towardCamera=v.scale(-1/distance);
            double cosine=towardCamera.dot(source.normal);
            double intensity=source.kind.intensity(time,cosine);
            if (intensity<=.001) continue;
            // Pull the billboard toward the eye along the same ray. Scaling both position
            // and radius preserves the projected center and size, even at grazing angles.
            double scale=AviationLights.lensScale(distance,cosine);
            v=v.scale(scale);
            double radius=(.68+.012*distance)*Math.sqrt(intensity)*scale;
            // Additive passes double the energy without clipping the vertex alpha.
            for (int pass=0;pass<2;pass++) {
                sprite(out,matrix,v,right,up,radius,source.kind.color(),Math.min(1,intensity));
                sprite(out,matrix,v,right,up,radius*.29,0xffffff,Math.min(.86,intensity*.72));
            }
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
