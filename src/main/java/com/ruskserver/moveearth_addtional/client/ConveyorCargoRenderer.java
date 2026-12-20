package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorPackets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class ConveyorCargoRenderer {
    private record Motion(ConveyorPackets.Cargo cargo, long start) {}
    private static final List<Motion> MOVING = new ArrayList<>();

    private ConveyorCargoRenderer() {}

    public static void receive(ConveyorPackets.Cargo cargo) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(cargo.dimension()) || cargo.path().isEmpty()) return;
        MOVING.removeIf(motion -> motion.cargo().dimension().equals(cargo.dimension())
                && motion.cargo().path().getFirst().equals(cargo.path().getFirst()));
        if (!cargo.stack().isEmpty() && cargo.ticks() > 0) MOVING.add(new Motion(cargo, level.getGameTime()));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { MOVING.clear(); }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || MOVING.isEmpty()) return;
        var game = Minecraft.getInstance();
        var level = game.level;
        if (level == null) return;
        var eye = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffer = game.renderBuffers().bufferSource();
        MOVING.removeIf(m -> !level.dimension().location().equals(m.cargo().dimension())
                || level.getGameTime() >= m.start() + m.cargo().ticks());
        for (var motion : MOVING) {
            var path = motion.cargo().path();
            float fraction = Mth.clamp((level.getGameTime() - motion.start()
                    + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / motion.cargo().ticks(), 0, 1);
            float section = fraction * (path.size() - 1);
            int index = (int) section;
            Vec3 point = path.get(index).lerp(path.get(Math.min(path.size() - 1, index + 1)), section - index);
            point = LunarShips.projectBacking(level, point).orElse(point);
            pose.pushPose();
            pose.translate(point.x - eye.x, point.y - eye.y, point.z - eye.z);
            pose.scale(.72F, .72F, .72F);
            game.getItemRenderer().renderStatic(motion.cargo().stack(), ItemDisplayContext.GROUND,
                    LevelRenderer.getLightColor(level, BlockPos.containing(point)), OverlayTexture.NO_OVERLAY,
                    pose, buffer, level, 0);
            pose.popPose();
        }
        buffer.endBatch();
    }
}
