package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.flight.BuildersWand;
import com.ruskserver.moveearth_addtional.flight.WandPreview.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;

@EventBusSubscriber(modid="moveearth_addtional",value=Dist.CLIENT)
public final class WandOverlay {
    private static ClientLevel level;
    private static Aim aim;
    private static BlockPos anchor;
    private static View view;
    private static long refresh, expires;

    public static void update(View result) {
        if (level==null || !result.aim().equals(aim) || !level.dimension().location().equals(result.dimension())) return;
        view=result.cells().isEmpty()?null:result;
        expires=level.getGameTime()+10;
    }

    private static InteractionHand hand(Minecraft mc) {
        if (mc.player==null || mc.level==null || mc.screen!=null || mc.options.hideGui || mc.player.isSpectator()) return null;
        if (mc.player.getMainHandItem().getItem() instanceof BuildersWand) return InteractionHand.MAIN_HAND;
        return mc.player.getOffhandItem().getItem() instanceof BuildersWand?InteractionHand.OFF_HAND:null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        var hand=hand(mc);
        var hit=hand==null?null:LunarClient.targetedBackingBlock().orElse(null);
        BlockPos origin=null;
        if (hit!=null) {
            origin=LunarClient.renderFrame(hit.getBlockPos(),1).map(LunarClient.RenderFrame::backingOrigin).orElse(null);
            if (origin==null) hit=null;
        } else if (hand!=null && mc.hitResult instanceof BlockHitResult block && block.getType()==HitResult.Type.BLOCK) hit=block;
        if (hit==null || mc.getConnection()==null || !mc.getConnection().hasChannel(Aim.TYPE)) {
            level=null;
            view=null;
            aim=null;
            return;
        }
        var next=new Aim(hit.getBlockPos().immutable(),hit.getDirection(),hand);
        if (level!=mc.level || !next.equals(aim) || !java.util.Objects.equals(anchor,origin)) {
            level=mc.level;
            anchor=origin;
            aim=next;
            view=null;
            refresh=0;
        }
        long now=level.getGameTime();
        if (now>=expires) view=null;
        if (now>=refresh) {
            PacketDistributor.sendToServer(aim);
            refresh=now+4;
        }
    }

    private static boolean visible(Minecraft mc) {
        return view!=null && mc.level==level && hand(mc)==aim.hand();
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (!VehicleRenderFrame.overlayPass(event)) return;
        var mc=Minecraft.getInstance();
        if (!visible(mc)) return;
        var stack=event.getPoseStack();
        var base=anchor==null?aim.source():anchor;
        var hull=anchor==null?null:LunarClient.renderedHull(anchor,event.getRenderTick()).orElse(null);
        if (anchor!=null && hull==null) return;
        stack.pushPose();
        VehicleRenderFrame.apply(event,hull==null?null:hull.transform(),hull==null?base:BlockPos.ZERO);
        var buffers=mc.renderBuffers().bufferSource();
        var layer=Sheets.translucentCullBlockSheet();
        var ghost=new Ghost(buffers.getBuffer(layer));
        for (var cell:view.cells()) {
            var pos=cell.pos().subtract(base);
            stack.pushPose();
            stack.translate(pos.getX(),pos.getY(),pos.getZ());
            ghost.ready=cell.ready();
            mc.getBlockRenderer().renderSingleBlock(cell.state(),stack,ignored->ghost,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
        buffers.endBatch(layer);
        var lines=buffers.getBuffer(RenderType.lines());
        for (var cell:view.cells()) {
            var pos=cell.pos().subtract(base);
            float gb=cell.ready()?1:.16f;
            var shape=cell.state().getShape(level,cell.pos());
            if (!shape.isEmpty()) LevelRenderer.renderLineBox(stack,lines,shape.bounds().move(pos).inflate(.002),1,gb,gb,.92f);
        }
        stack.popPose();
        buffers.endBatch(RenderType.lines());
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (!visible(mc)) return;
        var gui=event.getGuiGraphics();
        boolean shortfall=view.available()<view.required();
        var label=view.cells().stream().noneMatch(Cell::ready) && !shortfall
                ? Component.translatable("wand.moveearth_addtional.unavailable")
                : shortfall?Component.translatable("wand.moveearth_addtional.shortfall",view.available(),view.required())
                : Component.literal("× "+view.required());
        gui.drawCenteredString(mc.font,label,gui.guiWidth()/2,gui.guiHeight()/2+15,shortfall||view.required()==0?0xffff7676:0xffffffff);
    }

    private static final class Ghost implements VertexConsumer {
        final VertexConsumer out;
        boolean ready;
        Ghost(VertexConsumer out) { this.out=out; }
        public VertexConsumer addVertex(float x,float y,float z) { out.addVertex(x,y,z); return this; }
        public VertexConsumer setColor(int r,int g,int b,int a) {
            out.setColor(ready?r:255,ready?g:g/5,ready?b:b/5,a*2/5);
            return this;
        }
        public VertexConsumer setUv(float u,float v) { out.setUv(u,v); return this; }
        public VertexConsumer setUv1(int u,int v) { out.setUv1(u,v); return this; }
        public VertexConsumer setUv2(int u,int v) { out.setUv2(u,v); return this; }
        public VertexConsumer setNormal(float x,float y,float z) { out.setNormal(x,y,z); return this; }
    }
}
