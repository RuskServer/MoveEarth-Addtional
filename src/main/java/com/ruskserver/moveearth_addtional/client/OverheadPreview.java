package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.*;
import com.ruskserver.moveearth_addtional.industry.*;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoutingPackets.Selection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;

@EventBusSubscriber(modid="moveearth_addtional",value=Dist.CLIENT)
public final class OverheadPreview implements BlockEntityRenderer<OverheadNode> {
    @EventBusSubscriber(modid="moveearth_addtional",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Utilities.OVERHEAD.get(), ctx->new OverheadPreview());
        }
    }

    @Override public AABB getRenderBoundingBox(OverheadNode node) {
        AABB bounds=new AABB(node.getBlockPos());
        for (var edge:node.links()) bounds=bounds.minmax(new AABB(edge.peer()));
        return bounds.inflate(1.5,7,1.5);
    }
    @Override public int getViewDistance() { return 128; }
    @Override public void render(OverheadNode node,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var pos=node.getBlockPos();
        for (var edge:node.links()) {
            if (pos.asLong()>=edge.peer().asLong()) continue;
            var other=node.peer(edge);
            if (other==null) continue;
            var span=new WireSpan(node.contact(edge.socket()),other.contact(other.link(pos).socket()));
            draw(span,Vec3.atLowerCornerOf(pos),buffers.getBuffer(RenderType.debugQuads()),pose.last().pose(),0);
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int color) {
        out.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(color);
    }
    private static final int[] COPPER={0xffe99754,0xff9e4927,0xff65301d,0xffbe5c2e};
    private static void draw(WireSpan span,Vec3 origin,VertexConsumer out,Matrix4f m,int tint) {
        var delta=span.end().subtract(span.start());
        var side=delta.horizontalDistanceSqr()<1e-9 ? new Vec3(1,0,0) : new Vec3(-delta.z,0,delta.x).normalize();
        var up=side.cross(delta).normalize().scale(.021);
        side=side.scale(.021);
        Vec3[] offsets={up.subtract(side),up.add(side),side.subtract(up),side.add(up).reverse()};
        int count=Math.clamp(span.cost(),6,32);
        Vec3 a=span.start().subtract(origin);
        for (int i=1;i<=count;i++) {
            Vec3 b=span.point((double)i/count).subtract(origin);
            for (int k=0;k<4;k++) {
                int color=tint==0 ? COPPER[k] : tint;
                Vec3 u=offsets[k], v=offsets[(k+1)%4];
                vertex(out,m,a.add(u),color);
                vertex(out,m,b.add(u),color);
                vertex(out,m,b.add(v),color);
                vertex(out,m,a.add(v),color);
            }
            a=b;
        }
    }

    private static Selection selected;
    private static int expires;
    private static Component label;
    private static int color;
    public static void sync(Selection packet) {
        selected=packet.start()==null ? null : packet;
        var player=Minecraft.getInstance().player;
        expires=player==null ? 0 : player.tickCount+2400;
        label=null;
    }
    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut e) { selected=null; label=null; }
    private static void hint(boolean ok,String key,Object... args) {
        color=ok?0xff75edbe:0xffff856e;
        label=Component.translatable("wire.moveearth_addtional."+key,args);
    }
    @SubscribeEvent static void guide(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        label=null;
        var game=Minecraft.getInstance();
        if (selected==null || game.level==null || game.player==null || game.screen!=null
                || !selected.dimension().equals(game.level.dimension().location()) || game.player.tickCount>expires) return;
        var stack=game.player.getMainHandItem();
        if (!(stack.getItem() instanceof OverheadWireItem)) stack=game.player.getOffhandItem();
        if (!(stack.getItem() instanceof OverheadWireItem)) return;
        var a=OverheadNode.at(game.level,selected.start());
        if (a==null || game.hitResult==null) return;
        var b=game.hitResult instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK
                ? OverheadNode.at(game.level,h.getBlockPos()) : null;
        if (a==b) { hint(true,"cancel"); return; }
        var target=b==null?game.player.blockPosition():b.getBlockPos();
        int x=a.socket(target),y=b==null?0:b.socket(a.getBlockPos());
        if (x<0 || y<0) { hint(false,"full"); return; }
        var span=new WireSpan(a.contact(x),b==null?game.hitResult.getLocation():b.contact(y));
        int cost=span.cost(),max=selected.slot();
        if (b!=null && a.link(target)!=null) hint(false,"unlink");
        else if (cost>max) hint(false,"long",cost,max);
        else if (!game.player.isCreative() && stack.getCount()<cost) hint(false,"short",cost);
        else hint(true,b==null?"aim":"ready",cost,max);
        var buffers=game.renderBuffers().bufferSource();
        draw(span,e.getCamera().getPosition(),buffers.getBuffer(RenderType.debugQuads()),e.getPoseStack().last().pose(),color);
        buffers.endBatch(RenderType.debugQuads());
    }
    @SubscribeEvent static void hud(RenderGuiEvent.Post e) {
        var game=Minecraft.getInstance();
        if (label==null || game.options.hideGui || game.screen!=null) return;
        var g=e.getGuiGraphics();
        g.drawCenteredString(game.font,label,g.guiWidth()/2,g.guiHeight()-65,color);
    }
}
