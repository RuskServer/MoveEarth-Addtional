package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TurretDisplayRenderer implements BlockEntityRenderer<TurretDisplayEntity> {
    public TurretDisplayRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.TURRET_DISPLAY.get(), TurretDisplayRenderer::new);
    }

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "block/turret/" + name));
    }

    private static final ModelResourceLocation STEAM_BASE = model("steam_base"), STEAM_TOP = model("steam_top"),
            ELECTRIC_BASE = model("electric_base"), ELECTRIC_TOP = model("electric_top");

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
        event.register(STEAM_BASE);
        event.register(STEAM_TOP);
        event.register(ELECTRIC_BASE);
        event.register(ELECTRIC_TOP);
    }

    private static final WeakHashMap<TurretDisplayEntity, Motion> poses = new WeakHashMap<>();

    static final class Motion {
        float yaw, pitch;
        private double last = Double.NaN;

        void sample(double time, float heading, float elevation) {
            double dt = time - last;
            last = time;
            if (!Double.isFinite(dt) || dt < 0 || dt > 20) {
                yaw = heading;
                pitch = elevation;
                return;
            }
            float weight = (float) -Math.expm1(-dt * .32);
            yaw = Mth.wrapDegrees(yaw + Mth.wrapDegrees(heading - yaw) * weight);
            pitch = Mth.lerp(weight, pitch, elevation);
        }
    }

    private static void draw(TurretDisplayEntity display, ModelResourceLocation model, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        var game = Minecraft.getInstance();
        game.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                display.getBlockState(), game.getModelManager().getModel(model), 1, 1, 1, light, overlay);
    }

    @Override
    public void render(TurretDisplayEntity display, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (display.getLevel() == null) return;
        var state = display.getBlockState();
        boolean steam = state.is(ModBlocks.STEAM_TURRET.get());
        var motion = poses.computeIfAbsent(display, unused -> new Motion());
        motion.sample((double) display.getLevel().getGameTime() + partialTick, display.heading(), display.elevation());
        var facing = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.translate(-.5, 0, -.5);
        draw(display, steam ? STEAM_BASE : ELECTRIC_BASE, pose, buffers, light, overlay);
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(motion.yaw));
        pose.translate(-.5, 0, -.5);
        draw(display, steam ? STEAM_TOP : ELECTRIC_TOP, pose, buffers, light, overlay);
        pose.popPose();
        var design = display.design();
        if (design == null) return;
        var mesh = CannonMesh.of(design);
        var box = mesh.bounds;
        double scale = scale(design.chamber(), box);
        pose.pushPose();
        pose.translate(.5, 1.68, .5);
        pose.mulPose(Axis.YP.rotationDegrees(motion.yaw - 90 - facing.toYRot()));
        pose.mulPose(Axis.ZP.rotationDegrees(motion.pitch));
        pose.translate(-.90 - CannonMotion.offset(display.getBlockPos()), -.484, 0);
        pose.scale((float) scale, (float) scale, (float) scale);
        pose.translate(-box.minX, -box.minY, -box.getCenter().z);
        mesh.draw(pose.last(), buffers, light, overlay);
        pose.popPose();
    }

    private static double scale(int chamber, AABB box) {
        double scale = Math.min(1, Math.min(2.0 / chamber, 7.0 / box.getXsize()));
        return Math.min(scale, Math.min(1.09 / box.getZsize(), .98 / box.getYsize()));
    }

    /** Resolve the flash at the rendered tip; the server interaction point is on the casing. */
    public static Vec3 tip(TurretDisplayEntity display, Vec3 fallback) {
        var design = display.design();
        var motion = poses.get(display);
        if (motion == null || design == null) return fallback;
        var box = CannonMesh.of(design).bounds;
        double scale = scale(design.chamber(), box);
        var facing = display.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        var offset = new Vec3(box.getXsize() * scale - .90 - CannonMotion.offset(display.getBlockPos()),
                (design.boreHeight() - box.minY) * scale - .484, -box.getCenter().z * scale);
        return Vec3.atBottomCenterOf(display.getBlockPos()).add(0, 1.68, 0)
                .add(offset.zRot((float) -Math.toRadians(motion.pitch))
                        .yRot((float) Math.toRadians(motion.yaw - 90 - facing.toYRot())));
    }

    @Override
    public AABB getRenderBoundingBox(TurretDisplayEntity display) {
        return new AABB(display.getBlockPos()).inflate(7);
    }
}
