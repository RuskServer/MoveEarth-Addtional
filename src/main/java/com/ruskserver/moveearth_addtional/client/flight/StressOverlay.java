package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.ruskserver.moveearth_addtional.flight.StressGoggles;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="moveearth_addtional",value=Dist.CLIENT)
public final class StressOverlay {
    private record Entry(StressGoggles.Scan scan,long expires) {}
    private static final Map<BlockPos,Entry> ACTIVE=new HashMap<>();
    private static ClientLevel world;

    public static void update(StressGoggles.Scan scan) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || !StressGoggles.worn(mc.player)
                || !mc.level.dimension().location().equals(scan.dimension())) return;
        if (world!=mc.level) ACTIVE.clear();
        world=mc.level;
        ACTIVE.put(scan.anchor(),new Entry(scan,world.getGameTime()+9));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(world==null) return;
        var mc=Minecraft.getInstance();
        if (mc.level!=world || mc.player==null || !StressGoggles.worn(mc.player)) {
            ACTIVE.clear();
            world=null;
        } else ACTIVE.values().removeIf(entry->entry.expires<world.getGameTime());
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (!VehicleRenderFrame.overlayPass(event) || ACTIVE.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if (mc.level!=world || mc.player==null || !StressGoggles.worn(mc.player)) return;
        var stack=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var lines=buffers.getBuffer(RenderType.lines());
        for(var entry:ACTIVE.values()) {
            var scan=entry.scan;
            var hull=VehicleRenderFrame.attachedHull(scan.anchor(),scan.generation(),event.getRenderTick());
            if (hull==null) continue;
            stack.pushPose();
            VehicleRenderFrame.apply(event,hull.transform(),BlockPos.ZERO);
            for(var point:scan.points()) {
                int load=point.percent();
                float green=load>=100?.09f:load>=75?.47f:.88f;
                LevelRenderer.renderLineBox(stack,lines,new AABB(point.cell()).inflate(.008),1f,green,.08f,1f);
            }
            stack.popPose();
        }
        buffers.endBatch(RenderType.lines());
    }
}
