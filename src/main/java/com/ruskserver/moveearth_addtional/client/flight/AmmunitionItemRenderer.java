package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.item.ModItems;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AmmunitionItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final Map<CustomData,AmmunitionDesign> DESIGNS = new WeakHashMap<>();
    private static final RenderType LAYER = RenderType.entityCutoutNoCull(AmmunitionPreviewModel.TEXTURE);

    private AmmunitionItemRenderer(Minecraft client) {
        super(client.getBlockEntityRenderDispatcher(),client.getEntityModels());
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private AmmunitionItemRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new AmmunitionItemRenderer(Minecraft.getInstance());
                return renderer;
            }
        },ModItems.CHAIN_GUN_ROUND.get());
    }

    private static AmmunitionDesign design(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return AmmunitionDesign.DEFAULT;
        return DESIGNS.computeIfAbsent(data, key -> {
            var value = AmmunitionDesign.fromRounds(stack);
            return value == null ? AmmunitionDesign.DEFAULT : value;
        });
    }

    public static void renderAcrossSlots(GuiGraphics graphics, ItemStack stack, Rect area) {
        var design = design(stack);
        AmmunitionPreviewModel.Mesh.of(design).card.drawCard(graphics,area,design);
    }

    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                       MultiBufferSource buffers, int light, int overlay) {
        var mesh = AmmunitionPreviewModel.Mesh.of(design(stack));
        float scale = (float)((context == ItemDisplayContext.GUI ? 1.08 : .96)/mesh.length);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.ZP.rotationDegrees(context == ItemDisplayContext.GUI ? 45 : 72));
        pose.mulPose(Axis.YP.rotationDegrees(10));
        pose.scale(scale,scale,scale);
        pose.translate(-mesh.center,0,0);
        drawMesh(mesh,pose,buffers,light,overlay,true);
        pose.popPose();
    }

    static void drawMesh(AmmunitionPreviewModel.Mesh mesh, PoseStack pose, MultiBufferSource buffers,
                         int light, int overlay, boolean itemShading) {
        var matrix = pose.last();
        var vertices = buffers.getBuffer(LAYER);
        for (var face : mesh.surface) {
            var n = face.normal();
            int shade = itemShading ? face.shade() : 255;
            for (int i=0; i<4; i++) {
                var p = face.points()[i];
                vertices.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                        .setColor(shade,shade,shade,255)
                        .setUv(face.u(i),AmmunitionPreviewModel.Panel.v(i))
                        .setOverlay(overlay).setLight(light).setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);
            }
        }
    }
}
