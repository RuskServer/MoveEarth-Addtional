package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.industry.OrdnanceEntity;
import com.ruskserver.moveearth_addtional.industry.SteamOrdnance;
import net.minecraft.client.Minecraft;
import com.ruskserver.moveearth_addtional.client.MachineLighting;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SteamOrdnanceRenderer implements BlockEntityRenderer<OrdnanceEntity> {
    private static final ModelResourceLocation STEAM_SOCKET = model("steam_socket");
    private static final ModelResourceLocation PRESS = model("press_shell"), PRESS_HEAD = model("press_head"),
            PRESS_NEEDLE = model("press_needle"), PRESS_INDICATOR = model("press_indicator"),
            FORGE_HEAD = model("forge_head"), BAY = model("forge_bay"), END = model("forge_end"),
            CARRIAGE = model("forge_carriage"), TOOL = model("forge_tool");

    public SteamOrdnanceRenderer(BlockEntityRendererProvider.Context context) {}

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                "block/steam_ordnance/"+name));
    }

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
        for (var id : new ModelResourceLocation[]{PRESS, PRESS_HEAD, PRESS_NEEDLE, PRESS_INDICATOR, FORGE_HEAD, BAY, END, CARRIAGE, TOOL, STEAM_SOCKET})
            event.register(id);
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SteamOrdnance.ENTITY.get(), SteamOrdnanceRenderer::new);
    }

    @Override public void render(OrdnanceEntity entity, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int length = entity.displayLength();
        if (length == 0 || !entity.showsMechanism()) return;
        float progress = entity.displayFraction(partial);
        light = workspaceLight(entity, 0, light);
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-entity.front().toYRot()));
        pose.translate(-.5,0,-.5);
        drawSteamSocket(entity, 0, 0, 90, pose, buffers, light, overlay);
        drawSteamSocket(entity, entity.rearSteamColumn(), entity.rearSteamDepth(), 180, pose, buffers, light, overlay);
        if (entity.forge()) {
            renderForge(entity, length, progress, pose, buffers, light, overlay);
        } else {
            draw(entity, PRESS, pose, buffers, light, overlay);
            float frame = entity.displayPressFrame(partial);
            float stroke = ramp(frame, 11, 26) - ramp(frame, 32, 43);
            float needle = 13 * ramp(frame, 1, 11) + 73 * ramp(frame, 11, 29)
                    - 25 * ramp(frame, 29, 38) - 61 * ramp(frame, 38, 53);
            float glow = ramp(frame, 11, 22) - ramp(frame, 42, 52);
            int lampLight = LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * glow)),
                    LightTexture.sky(light));
            draw(entity, PRESS_INDICATOR, pose, buffers, lampLight, overlay, .45f + .55f * glow);
            pose.pushPose();
            pose.translate(2.5,1.21,0);
            pose.mulPose(Axis.ZP.rotationDegrees(needle));
            pose.translate(-2.5,-1.21,0);
            draw(entity, PRESS_NEEDLE, pose, buffers, light, overlay);
            pose.popPose();
            pose.translate(0,-.42*stroke,0);
            draw(entity, PRESS_HEAD, pose, buffers, light, overlay);
        }
        pose.popPose();
    }

    private static float ramp(float frame, int start, int end) {
        float t = Math.clamp((frame - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void drawSteamSocket(OrdnanceEntity entity, int x, int z, float angle, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(x + .5, 0, z + .5);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-.5, 0, -.5);
        var outlet = entity.getBlockPos().relative(entity.front().getClockWise(), x)
                .relative(entity.front().getOpposite(), z);
        var face = z == 0 ? entity.front().getCounterClockWise() : entity.front().getOpposite();
        draw(entity, STEAM_SOCKET, pose, buffers, MachineLighting.sample(entity, outlet.relative(face), light), overlay);
        pose.popPose();
    }

    private static int workspaceLight(OrdnanceEntity entity, int column, int fallback) {
        var pos = entity.getBlockPos().relative(entity.front().getClockWise(), column).above();
        return MachineLighting.sample(entity, pos, fallback);
    }

    private void renderForge(OrdnanceEntity entity, int length, float progress, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        draw(entity, FORGE_HEAD, pose, buffers, light, overlay);
        pose.pushPose();
        pose.translate(4,0,0);
        for (int x=4; x<length-1; x++) {
            draw(entity,BAY,pose,buffers,workspaceLight(entity, x, light),overlay);
            pose.translate(1,0,0);
        }
        draw(entity,END,pose,buffers,workspaceLight(entity, length - 1, light),overlay);
        pose.popPose();
        var design = entity.displayDesign();
        boolean fits = design != null && design.barrel() <= length-5;
        double carriage = carriagePosition(fits ? design : null, progress);
        pose.pushPose();
        light = workspaceLight(entity, (int) carriage, light);
        pose.translate(carriage,0,0);
        draw(entity,CARRIAGE,pose,buffers,light,overlay);
        double phase = fits && progress > 0 && progress < .94
                ? (progress < .28 ? progress/.28 : ((progress-.28)*design.barrel()/.66)%1) : 1;
        pose.translate(0,-.30*(1-phase),Math.sin(phase*Math.PI*4)*.16);
        draw(entity,TOOL,pose,buffers,light,overlay);
        pose.popPose();
        if (fits && progress > 0) renderPrinting(design, progress, pose, buffers, light, overlay);
    }

    public static double carriagePosition(CannonDesign design, float progress) {
        if (design == null || progress <= 0 || progress >= 1) return 2.82;
        return progress < .28 ? 2.82 + 1.18 * progress/.28
                : 4 + (design.barrel()-.18)*Math.clamp((progress-.28)/.66,0,1);
    }

    public static void renderPrinting(CannonDesign design, float progress, PoseStack pose,
                                       MultiBufferSource buffers, int light, int overlay) {
        var mesh = CannonMesh.of(design);
        pose.pushPose();
        pose.translate(4 - design.chamber(), .83, 1.49);
        double transverse = Math.max(1, Math.max(mesh.bounds.getYsize() / 1.9, mesh.bounds.getZsize() / 2.25));
        pose.scale(1, (float) (1 / transverse), (float) (1 / transverse));
        pose.translate(0, -mesh.bounds.minY, -(mesh.bounds.minZ + mesh.bounds.maxZ) * .5);
        if (progress >= 1) {
            mesh.draw(pose.last(),buffers,light,overlay);
        } else {
            double phase = Math.clamp((progress-.28)/.66,0,1)*design.barrel();
            int bay = (int) phase;
            double begin = progress < .28 ? 0 : design.chamber()+bay;
            double end = progress < .28 ? design.chamber() : Math.min(design.length(),begin+1);
            double local = progress < .28 ? progress/.28 : phase-bay;
            double height = mesh.bounds.minY + Math.floor(local * 24) / 24 * mesh.bounds.getYsize();
            mesh.drawLayered(pose.last(),buffers,light,overlay,begin,end,height);
        }
        pose.popPose();
    }

    private static void draw(OrdnanceEntity entity, ModelResourceLocation model, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        draw(entity, model, pose, buffers, light, overlay, 1);
    }

    private static void draw(OrdnanceEntity entity, ModelResourceLocation model, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay, float tint) {
        var game = Minecraft.getInstance();
        game.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                entity.getBlockState(),game.getModelManager().getModel(model),tint,tint,tint,light,overlay);
    }

    @Override public AABB getRenderBoundingBox(OrdnanceEntity entity) {
        var origin = entity.getBlockPos();
        var end = origin.relative(entity.front().getClockWise(),Math.max(0,entity.displayLength()-1))
                .relative(entity.front().getOpposite(),entity.forge() ? 2 : 1).above(entity.forge() ? 2 : 1);
        return new AABB(origin).minmax(new AABB(end));
    }
}
