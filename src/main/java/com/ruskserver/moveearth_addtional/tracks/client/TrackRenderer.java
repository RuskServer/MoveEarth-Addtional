package com.ruskserver.moveearth_addtional.tracks.client;

import com.ruskserver.moveearth_addtional.tracks.geometry.TrackBeltMesh;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.tracks.TrackBlock;
import com.ruskserver.moveearth_addtional.tracks.TrackBlockEntity;
import com.ruskserver.moveearth_addtional.tracks.TrackRegistry;
import com.ruskserver.moveearth_addtional.tracks.TrackSize;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TrackRenderer implements BlockEntityRenderer<TrackBlockEntity> {
    private static final ResourceLocation BELT = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
            "textures/block/tracks/crawler_track.png");
    /** Render-thread scratch for the quantized along/height/radius triples of the loop being drawn. */
    private static double[] circles = new double[54];

    public TrackRenderer(BlockEntityRendererProvider.Context context) { }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(TrackRegistry.WHEEL_ENTITY.get(), TrackRenderer::new);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        for (TrackSize size : TrackSize.values()) {
            event.register(model(size, true));
            event.register(model(size, false));
            event.register(hubModel(size));
        }
    }

    private static ModelResourceLocation model(TrackSize size, boolean end) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                "block/tracks/" + (end ? "phys_track_" : "suspension_track_") + size.id() + "_wheel"));
    }

    private static ModelResourceLocation hubModel(TrackSize size) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                "block/tracks/suspension_track_" + size.id() + "_hub"));
    }

    @Override
    public void render(TrackBlockEntity wheel, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        TrackBlock block = wheel.track();
        Direction.Axis axle = wheel.getBlockState().getValue(TrackBlock.AXIS);
        if (axle == Direction.Axis.Y) return;
        // The pose translation is the camera-relative block origin, also for wheels on Lunar bodies.
        Matrix4f origin = pose.last().pose();
        double distanceSquared = (double) origin.m30() * origin.m30() + (double) origin.m31() * origin.m31()
                + (double) origin.m32() * origin.m32();
        double phase = wheel.clientPhase + wheel.beltSpeed * partialTick / 20.0;
        float compression = block.end ? 0 : wheel.renderedCompression(partialTick);
        pose.pushPose();
        pose.translate(0.5, 0.5 + block.size.restOffset(block.end) + compression, 0.5);
        if (axle == Direction.Axis.Z) pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.scale(1, wheel.radiusScale, wheel.radiusScale);
        if (!block.end) {
            pose.pushPose();
            pose.translate(-0.5, -0.5, -0.5);
            var hub = Minecraft.getInstance().getModelManager().getModel(hubModel(block.size));
            Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                    buffers.getBuffer(Sheets.cutoutBlockSheet()), wheel.getBlockState(), hub, 1, 1, 1, light, overlay);
            pose.popPose();
        }
        pose.mulPose(Axis.XP.rotation((float) ((axle == Direction.Axis.X ? phase : -phase) / wheel.radius())));
        pose.translate(-0.5, -0.5, -0.5);
        var model = Minecraft.getInstance().getModelManager().getModel(model(block.size, block.end));
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), wheel.getBlockState(), model, 1, 1, 1, light, overlay);
        pose.popPose();
        if (wheel.loopPositions.isEmpty() || wheel.getLevel() == null) return;
        TrackBeltMesh mesh = beltMesh(wheel, axle, block, partialTick);
        if (mesh == null) return;
        int detail = TrackBeltMesh.detail(distanceSquared);
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(BELT));
        double halfWidth = block.size.halfWidth();
        double thickness = block.size.beltThickness();
        double pitch = 0.28 * block.size.scale;
        double travel = axle == Direction.Axis.X ? phase : -phase;
        for (int index = 0; index < mesh.segments; index++) {
            double length = mesh.length[index];
            double alongStart = mesh.alongStart[index];
            double heightStart = mesh.heightStart[index];
            double alongDelta = mesh.alongEnd[index] - alongStart;
            double heightDelta = mesh.heightEnd[index] - heightStart;
            float normalAlong = (float) mesh.normalAlong[index];
            float normalHeight = (float) mesh.normalHeight[index];
            double insetAlong = normalAlong * thickness;
            double insetHeight = normalHeight * thickness;
            int pieces = TrackBeltMesh.pieces(length, pitch, detail);
            for (int part = 0; part < pieces; part++) {
                double from = (double) part / pieces;
                double to = (double) (part + 1) / pieces;
                double alongFrom = alongStart + alongDelta * from;
                double heightFrom = heightStart + heightDelta * from;
                double alongTo = alongStart + alongDelta * to;
                double heightTo = heightStart + heightDelta * to;
                float textureFrom = (float) ((mesh.distance[index] + length * from + travel) / pitch);
                float textureTo = textureFrom + (float) (length / pieces / pitch);
                vertex(vertices, pose, axle, 0.5 - halfWidth, alongFrom, heightFrom, 0, textureFrom, normalAlong, normalHeight, light);
                vertex(vertices, pose, axle, 0.5 + halfWidth, alongFrom, heightFrom, 1, textureFrom, normalAlong, normalHeight, light);
                vertex(vertices, pose, axle, 0.5 + halfWidth, alongTo, heightTo, 1, textureTo, normalAlong, normalHeight, light);
                vertex(vertices, pose, axle, 0.5 - halfWidth, alongTo, heightTo, 0, textureTo, normalAlong, normalHeight, light);
                if (detail >= 2) continue;
                vertex(vertices, pose, axle, 0.5 - halfWidth, alongFrom - insetAlong, heightFrom - insetHeight,
                        0, textureFrom, -normalAlong, -normalHeight, light);
                vertex(vertices, pose, axle, 0.5 - halfWidth, alongTo - insetAlong, heightTo - insetHeight,
                        0, textureTo, -normalAlong, -normalHeight, light);
                vertex(vertices, pose, axle, 0.5 + halfWidth, alongTo - insetAlong, heightTo - insetHeight,
                        1, textureTo, -normalAlong, -normalHeight, light);
                vertex(vertices, pose, axle, 0.5 + halfWidth, alongFrom - insetAlong, heightFrom - insetHeight,
                        1, textureFrom, -normalAlong, -normalHeight, light);
                if (detail >= 1) continue;
                for (int side = -1; side <= 1; side += 2) {
                    double across = 0.5 + side * halfWidth;
                    sideVertex(vertices, pose, axle, across, alongFrom, heightFrom, 0, textureFrom, side, light);
                    sideVertex(vertices, pose, axle, across, alongTo, heightTo, 0, textureTo, side, light);
                    sideVertex(vertices, pose, axle, across, alongTo - insetAlong, heightTo - insetHeight, 1, textureTo, side, light);
                    sideVertex(vertices, pose, axle, across, alongFrom - insetAlong, heightFrom - insetHeight, 1, textureFrom, side, light);
                }
            }
        }
    }

    /**
     * Returns the loop outline, rebuilding it only when a member's quantized position or radius changed.
     * Returns null while a member is not loaded on the client.
     */
    private static TrackBeltMesh beltMesh(TrackBlockEntity wheel, Direction.Axis axle, TrackBlock block,
                                          float partialTick) {
        int count = wheel.loopPositions.size() * 3;
        if (circles.length < count) circles = new double[count];
        BlockPos origin = wheel.getBlockPos();
        int index = 0;
        for (BlockPos pos : wheel.loopPositions) {
            if (!(wheel.getLevel().getBlockEntity(pos) instanceof TrackBlockEntity member)) return null;
            double along = axle == Direction.Axis.X ? pos.getZ() - origin.getZ() : pos.getX() - origin.getX();
            circles[index++] = TrackBeltMesh.quantize(along + 0.5);
            circles[index++] = TrackBeltMesh.quantize(pos.getY() - origin.getY() + 0.5
                    + member.track().size.restOffset(member.track().end)
                    + (member.track().end ? 0 : member.renderedCompression(partialTick)));
            circles[index++] = TrackBeltMesh.quantize(member.radius() + block.size.beltThickness());
        }
        TrackBeltMesh mesh = wheel.beltMesh;
        if (mesh == null || !mesh.matches(circles, count)) wheel.beltMesh = mesh = TrackBeltMesh.build(circles, count);
        return mesh;
    }

    private static void vertex(VertexConsumer vertices, PoseStack pose, Direction.Axis axle,
                               double across, double along, double height, float textureAcross, float textureAlong,
                               float normalAlong, float normalHeight, int light) {
        vertices.addVertex(pose.last(), (float) (axle == Direction.Axis.X ? across : along), (float) height,
                        (float) (axle == Direction.Axis.X ? along : across))
                .setColor(255, 255, 255, 255).setUv(textureAcross, textureAlong)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(), axle == Direction.Axis.X ? 0 : normalAlong, normalHeight,
                        axle == Direction.Axis.X ? normalAlong : 0);
    }

    private static void sideVertex(VertexConsumer vertices, PoseStack pose, Direction.Axis axle,
                                   double across, double along, double height, float textureAcross,
                                   float textureAlong, int side, int light) {
        vertices.addVertex(pose.last(), (float) (axle == Direction.Axis.X ? across : along), (float) height,
                        (float) (axle == Direction.Axis.X ? along : across))
                .setColor(255, 255, 255, 255).setUv(textureAcross, textureAlong)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(), axle == Direction.Axis.X ? side : 0, 0, axle == Direction.Axis.Z ? side : 0);
    }

    @Override
    public AABB getRenderBoundingBox(TrackBlockEntity wheel) {
        return wheel.loopRenderBounds();
    }
}
