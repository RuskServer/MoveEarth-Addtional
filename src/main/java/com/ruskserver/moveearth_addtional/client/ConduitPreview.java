package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.routing.RoutedConduitItem;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRouting;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoutingPackets;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class ConduitPreview {
    private static Direction startFace;
    private static ConduitRoutingPackets.Selection selection;
    private static RoutedConduitItem selectedItem;
    private static ConduitRoute.Plan preview;
    private static BlockPos target;
    private static List<AABB> ghost = List.of();
    private static boolean useHeld;

    private ConduitPreview() {}

    public static void sync(ConduitRoutingPackets.Selection packet) {
        sync(packet, null);
    }

    public static void sync(ConduitRoutingPackets.Selection packet, Direction face) {
        startFace = face;
        var game = Minecraft.getInstance();
        selectedItem = game.player != null && game.player.getMainHandItem().getItem() instanceof RoutedConduitItem item
                ? item : null;
        selection = packet.start() == null || selectedItem == null ? null : packet;
        preview = null;
        target = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        selection = null;
        selectedItem = null;
        preview = null;
        target = null;
        useHeld = false;
    }

    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft game = Minecraft.getInstance();
        if (!event.isUseItem() || !routingAvailable(game) || game.player.isSecondaryUseActive()
                || !(game.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.getHand() != InteractionHand.MAIN_HAND || useHeld) return;

        useHeld = true;
        var item = (RoutedConduitItem) game.player.getMainHandItem().getItem();
        var displayed = preview;
        if (selection != null) {
            var face = ConduitRoute.routeFace(game.player, item, hit);
            BlockPos aimed = ConduitRoute.endpoint(game.player, item, hit);
            if (aimed != null && (!aimed.equals(selection.start()) || startFace != null && face != startFace) && (!aimed.equals(target) || displayed == null || startFace != null)) {
                displayed = ConduitRoute.plan(game.player, item, selection.start(), aimed, startFace, face);
            }
        }
        PacketDistributor.sendToServer(new ConduitRoutingPackets.Click(hit, displayed == null ? 0 : displayed.signature(item)));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (!game.options.keyUse.isDown()) useHeld = false;
        if (selection != null && (!routingAvailable(game) || selection.slot() != game.player.getInventory().selected
                || !game.player.getMainHandItem().is(selectedItem)
                || !selection.dimension().equals(game.level.dimension().location()))) {
            selection = null;
            selectedItem = null;
        }
        preview = null;
        target = null;
        ghost = List.of();
        if (selection == null || game.player.isSecondaryUseActive()) return;
        if (game.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var face = ConduitRoute.routeFace(game.player, selectedItem, hit);
            target = ConduitRoute.endpoint(game.player, selectedItem, hit);
            if (target != null && (!target.equals(selection.start()) || startFace != null && face != startFace)) {
                preview = ConduitRoute.plan(game.player, selectedItem, selection.start(), target, startFace, face);
                ghost = preview.placements().stream().flatMap(piece -> piece.shape(game.level).toAabbs().stream()
                        .map(part -> part.move(piece.pos()))).toList();
            }
        }
    }

    @SubscribeEvent
    public static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft game = Minecraft.getInstance();
        if (selection == null || !routingAvailable(game) || game.player.isSecondaryUseActive()) return;
        var camera = event.getCamera().getPosition();
        var buffers = game.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        var lines = buffers.getBuffer(RenderType.lines());
        boolean ready = usablePreview(game);
        float red = ready ? 0.19F : 1F;
        float green = ready ? 0.86F : 0.35F;
        float blue = ready ? 0.91F : 0.28F;

        var anchor = new AABB(selection.start()).inflate(0.005D).move(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderLineBox(pose, lines, anchor, 1F, 0.73F, 0.3F, 1F);
        buffers.endBatch(RenderType.lines());
        if (preview == null) return;
        if (preview.route().isEmpty() && target != null) {
            LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()),
                    new AABB(target).inflate(0.005D).move(-camera.x, -camera.y, -camera.z), red, green, blue, 1F);
            buffers.endBatch(RenderType.lines());
            return;
        }

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        var filled = buffers.getBuffer(RenderType.debugFilledBox());
        for (AABB box : ghost) {
            LevelRenderer.addChainedFilledBoxVertices(pose, filled, box.minX, box.minY, box.minZ,
                    box.maxX, box.maxY, box.maxZ, red, green, blue, 0.33F);
        }
        buffers.endBatch(RenderType.debugFilledBox());
        lines = buffers.getBuffer(RenderType.lines());
        for (AABB box : ghost) {
            LevelRenderer.renderLineBox(pose, lines, box, red, green, blue, 0.88F);
        }
        if (preview.status() == ConduitRoute.Status.BLOCKED) {
            for (var piece : preview.placements()) {
                if (game.level.hasChunkAt(piece.pos()) && !game.level.getBlockState(piece.pos()).isAir()) {
                    LevelRenderer.renderLineBox(pose, lines, new AABB(piece.pos()).inflate(0.006D), red, green, blue, 1F);
                }
            }
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    @SubscribeEvent
    public static void renderHud(RenderGuiEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (selection == null || !routingAvailable(game) || game.options.hideGui || game.screen != null
                || game.player.isSecondaryUseActive()) return;
        Component text;
        if (target != null && target.equals(selection.start()) && preview == null) text = ConduitRouting.text("cancel_hint");
        else if (preview == null) text = ConduitRouting.text(startFace == null ? "aim" : "conveyor_aim");
        else if (preview.status() == ConduitRoute.Status.TOO_LONG) {
            text = ConduitRouting.text("too_long", ConduitRoute.MAX_POSITIONS);
        } else if (preview.status() == ConduitRoute.Status.BLOCKED) text = ConduitRouting.text("blocked");
        else if (preview.placements().isEmpty() && startFace == null) text = ConduitRouting.text("connected");
        else if (!usablePreview(game)) text = ConduitRouting.text("materials", selectedItem.getDescription(), preview.materialCost(game.level));
        else text = ConduitRouting.text("confirm", selectedItem.getDescription(), preview.materialCost(game.level));
        var graphics = event.getGuiGraphics();
        graphics.drawCenteredString(game.font, text, graphics.guiWidth() / 2, graphics.guiHeight() - 65, 0xFFF5E7D1);
    }

    private static boolean routingAvailable(Minecraft game) {
        return game.player != null && game.level != null && game.getConnection() != null
                && !game.player.isSpectator() && game.player.getAbilities().mayBuild
                && game.player.getMainHandItem().getItem() instanceof RoutedConduitItem
                && game.getConnection().hasChannel(ConduitRoutingPackets.Click.TYPE)
                && game.getConnection().hasChannel(ConduitRoutingPackets.Selection.TYPE);
    }

    private static boolean usablePreview(Minecraft game) {
        return preview != null && preview.status() == ConduitRoute.Status.READY
                && (game.player.getAbilities().instabuild
                || game.player.getMainHandItem().getCount() >= preview.materialCost(game.level));
    }
}
