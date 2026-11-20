package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Blue: immutable plant footprint. Green/amber: the owner's one-chunk defensive ring. */
@EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT)
public final class PlantZoneRenderer {
    private static CompoundTag zones=new CompoundTag();
    private static long updated;
    private PlantZoneRenderer() { }
    public static void update(CompoundTag data){zones=data==null?new CompoundTag():data.copy();updated=System.currentTimeMillis();}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){zones=new CompoundTag();}
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||System.currentTimeMillis()-updated>10000)return;
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        var buffers=mc.renderBuffers().bufferSource();var lines=buffers.getBuffer(RenderType.lines());var camera=event.getCamera().getPosition();
        var entries=zones.getList("Zones",Tag.TAG_COMPOUND);
        for(int i=0;i<entries.size();i++){
            var zone=entries.getCompound(i);int x=zone.getInt("X")*16,z=zone.getInt("Z")*16;double y=zone.getInt("Y")+.05;
            var core=new AABB(x,y,z,x+16,y+.2,z+16);var ring=new AABB(x-16,y,z-16,x+32,y+.2,z+32);
            if(!event.getFrustum().isVisible(ring))continue;
            LevelRenderer.renderLineBox(event.getPoseStack(),lines,core.move(-camera.x,-camera.y,-camera.z),.25f,.65f,1,1);
            LevelRenderer.renderLineBox(event.getPoseStack(),lines,ring.move(-camera.x,-camera.y,-camera.z),zone.getBoolean("Own")?.2f:1,.8f,.3f,1);
        }
        buffers.endBatch(RenderType.lines());
    }
}
