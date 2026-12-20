package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CannonItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final Map<CustomData, Optional<CannonDesign>> DESIGNS = new WeakHashMap<>();
    private record InventoryView(CannonDesign design, boolean hotbar) {}

    private static final Map<InventoryView, CannonPreviewModel> INVENTORY_VIEWS = new LinkedHashMap<>(16, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<InventoryView, CannonPreviewModel> eldest) {
            return size() > 48;
        }
    };

    private CannonItemRenderer(Minecraft client) {
        super(client.getBlockEntityRenderDispatcher(), client.getEntityModels());
    }

    @SubscribeEvent
    public static void registerModelProperty(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(ModItems.SHIP_CHAIN_GUN.get(),
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "has_cannon_design"),
                (stack, level, entity, seed) -> design(stack) == null ? 0 : 1));
    }

    @SubscribeEvent
    public static void registerRenderer(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private CannonItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new CannonItemRenderer(Minecraft.getInstance());
                return renderer;
            }
        }, ModItems.SHIP_CHAIN_GUN.get());
    }

    private static CannonDesign design(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        return DESIGNS.computeIfAbsent(data, ignored -> Optional.ofNullable(CannonDesign.fromItem(stack))).orElse(null);
    }

    public static void renderAcrossSlots(GuiGraphics graphics, ItemStack stack, Rect bounds) {
        renderInventoryView(graphics, stack, bounds, false);
    }

    public static void renderAcrossHotbar(GuiGraphics graphics, ItemStack stack, Rect bounds) {
        renderInventoryView(graphics, stack, bounds, true);
    }

    private static void renderInventoryView(GuiGraphics graphics, ItemStack stack, Rect bounds, boolean hotbar) {
        var configured = design(stack);
        var design = configured == null ? CannonDesign.DEFAULT : configured;
        INVENTORY_VIEWS.computeIfAbsent(new InventoryView(design, hotbar), ignored -> new CannonPreviewModel())
                .drawFitted(graphics, bounds, design, hotbar ? -.13 : -.23, hotbar ? .12 : .34);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        var design = design(stack);
        if (design == null) return;
        var mesh = CannonMesh.of(design);
        var bounds = mesh.bounds;
        var center = bounds.getCenter();
        // Fit large barrels and wide rotary assemblies into a slot without cropping the receiver or muzzle.
        float scale = (float) (.94 / Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize())));
        pose.pushPose();
        pose.translate(.5, .5, .5);
        pose.mulPose(Axis.XP.rotationDegrees(24));
        pose.mulPose(Axis.YP.rotationDegrees(-30));
        pose.scale(scale, scale, scale);
        pose.translate(-center.x, -center.y, -center.z);
        mesh.draw(pose.last(), buffers, light, overlay);
        pose.popPose();
    }
}
