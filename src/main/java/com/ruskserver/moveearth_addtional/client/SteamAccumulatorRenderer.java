package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.SteamAccumulatorEntity;
import com.ruskserver.moveearth_addtional.industry.SteamAge;
import net.minecraft.client.Minecraft;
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
public final class SteamAccumulatorRenderer implements BlockEntityRenderer<SteamAccumulatorEntity> {
    private static final ModelResourceLocation[] BODY = sizes("body"), BAND = sizes("band"),
            FRONT = sizes("front"), BACK = sizes("back");
    private static final ModelResourceLocation[] METERS = { model("meter0"), model("meter1"), model("meter2"), model("meter3") };
    private static final ModelResourceLocation NEEDLE = model("needle");

    private static ModelResourceLocation[] sizes(String name) {
        return new ModelResourceLocation[]{ model(name+1), model(name+2), model(name+3), model(name+4) };
    }

    public SteamAccumulatorRenderer(BlockEntityRendererProvider.Context context) {}

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                "block/accumulator/" + name));
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(NEEDLE);
        for (var parts : java.util.List.of(BODY, BAND, FRONT, BACK, METERS))
            for (var part : parts) event.register(part);
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SteamAge.ACCUMULATOR_ENTITY.get(), SteamAccumulatorRenderer::new);
    }

    @Override
    public void render(SteamAccumulatorEntity tank, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        int length = tank.displayLength(), width = tank.displayWidth();
        if (length < 1 || width < 1 || width > 4) return;
        int index = width - 1;
        var inward = tank.facing().getOpposite();
        var across = inward.getClockWise();
        var center = tank.getBlockPos().relative(across, width/2).above(width/2);
        int front = MachineLighting.sample(tank,center.relative(tank.facing()),light);
        int back = MachineLighting.sample(tank,center.relative(inward,length),light);
        int top = MachineLighting.sample(tank,center.relative(inward,length/2).above(width-width/2),light);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - tank.facing().toYRot()));
        pose.translate(-width*.5, (width-1)*.5, -.5);
        draw(tank, FRONT[index], pose, buffers, front, overlay);
        pose.pushPose();
        pose.translate(.5,.5,0);
        float gauge = .195f + .096f*index;
        pose.scale(gauge,gauge,1);
        pose.translate(0,-.115,0);
        pose.mulPose(Axis.ZP.rotationDegrees(-60+40*tank.displayCharge()));
        pose.translate(-.5,-.385,0);
        draw(tank, NEEDLE, pose, buffers, front, overlay);
        pose.popPose();
        if (width>1) for (int sign=-1; sign<=1; sign+=2) {
            pose.pushPose();
            pose.translate(sign*width*.299,0,0);
            draw(tank, METERS[tank.displayCharge()], pose, buffers, front, overlay);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0,0,.15);
        pose.scale(1,1,length-.30f);
        draw(tank, BODY[index], pose, buffers, top, overlay);
        pose.popPose();
        for (int z=1; z<length; z++) {
            pose.translate(0,0,1);
            draw(tank, BAND[index], pose, buffers, top, overlay);
        }
        pose.translate(0,0,1);
        draw(tank, BACK[index], pose, buffers, back, overlay);
        pose.popPose();
    }

    private static void draw(SteamAccumulatorEntity tank, ModelResourceLocation model, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        var game = Minecraft.getInstance();
        game.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                tank.getBlockState(), game.getModelManager().getModel(model), 1, 1, 1, light, overlay);
    }

    @Override
    public AABB getRenderBoundingBox(SteamAccumulatorEntity tank) {
        var start = tank.getBlockPos();
        var inward = tank.facing().getOpposite();
        int span = Math.max(0,tank.displayWidth()-1);
        var far = start.relative(inward, Math.max(0,tank.displayLength()-1))
                .relative(inward.getClockWise(),span).above(span);
        return new AABB(start).minmax(new AABB(far)).inflate(.125);
    }
}
