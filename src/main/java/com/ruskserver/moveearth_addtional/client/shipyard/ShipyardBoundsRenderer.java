package com.ruskserver.moveearth_addtional.client.shipyard;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT)
public final class ShipyardBoundsRenderer {
    private static AABB bounds;
    private static ResourceLocation dimension;
    private static long expires;
    private ShipyardBoundsRenderer() { }
    public static void update(CompoundTag tag){
        var mc=Minecraft.getInstance();bounds=null;
        if(mc.level==null)return;
        dimension=mc.level.dimension().location();expires=mc.level.getGameTime()+400;
        if(tag.getBoolean("Editing")&&tag.contains("Origin")){
            BlockPos o=BlockPos.of(tag.getLong("Origin"));dimension=ShipyardService.DESIGN.location();
            bounds=new AABB(o.getX(),o.getY(),o.getZ(),o.getX()+tag.getInt("W"),o.getY()+tag.getInt("H"),o.getZ()+tag.getInt("D"));
            expires=Long.MAX_VALUE;
        }else if(tag.contains("Min")&&tag.getString("Status").equals("READY")){
            BlockPos a=BlockPos.of(tag.getLong("Min")),b=BlockPos.of(tag.getLong("Max"));
            bounds=new AABB(a.getX()+1,a.getY(),a.getZ()+1,b.getX(),b.getY(),b.getZ());
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        var mc=Minecraft.getInstance();
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||bounds==null||mc.level==null
                ||!mc.level.dimension().location().equals(dimension)||mc.level.getGameTime()>expires)return;
        var camera=e.getCamera().getPosition();if(bounds.distanceToSqr(camera)>128*128)return;
        var buffers=mc.renderBuffers().bufferSource();
        LevelRenderer.renderLineBox(e.getPoseStack(),buffers.getBuffer(RenderType.lines()),bounds.move(-camera.x,-camera.y,-camera.z),.36F,.8F,1F,1F);
        buffers.endBatch(RenderType.lines());
    }
}
