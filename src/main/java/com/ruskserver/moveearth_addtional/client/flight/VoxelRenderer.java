package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class VoxelRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation MATERIALS=ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"textures/gui/voxel_materials.png");
    private static final RenderType LAYER=RenderType.entityCutoutNoCull(MATERIALS);
    private static final RenderType TRIM=RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"textures/gui/voxel_trim.png"));
    static void swatch(GuiGraphics g,Rect r,int index){
        int rgb=VoxelModel.tint(index);
        g.setColor((rgb>>16)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1);
        g.blit(MATERIALS,r.x()+2,r.y()+2,r.width()-4,r.height()-4,0f,index*16f,16,16,16,256);
        g.setColor(1,1,1,1);
    }
    private static final int[][] FACES={{0,2,3,1,0,0,-1},{4,5,7,6,0,0,1},{0,1,5,4,0,-1,0},
            {2,6,7,3,0,1,0},{0,4,6,2,-1,0,0},{1,3,7,5,1,0,0}};
    private VoxelRenderer(Minecraft mc){super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());}
    @SubscribeEvent public static void register(RegisterClientExtensionsEvent event){
        event.registerItem(new IClientItemExtensions(){
            private VoxelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new VoxelRenderer(Minecraft.getInstance());
                return renderer;
            }
        },ModItems.VOXEL_PROP.get());
    }
    static void draw(PoseStack pose,MultiBufferSource source,VoxelStyle style,int solo,int light,int overlay,int highlight){
        var boxes=VoxelModel.boxes(style);
        layer(pose,source,style,solo,light,overlay,highlight,boxes,false);
        var p=style.panels().get(5);
        if((solo<0||solo==5)&&!p.hidden()&&VoxelStyle.crest(5,p.shape()))
            layer(pose,source,style,solo,light,overlay,highlight,boxes,true);
    }
    private static void layer(PoseStack pose,MultiBufferSource source,VoxelStyle style,int solo,int light,int overlay,
                              int highlight,java.util.List<VoxelModel.Box> boxes,boolean trim){
        var out=source.getBuffer(trim?TRIM:LAYER);
        var matrix=pose.last();
        int order=0;
        for(var b:boxes){
            if((b.tile()>=0)!=trim||solo>=0&&(b.part()!=solo||b.companion()))continue;
            float offset=++order*.00028f;
            var panel=style.panels().get(b.part());
            int material=b.rgb()==VoxelModel.tint(panel.color())?panel.color():
                    panel.trim()>0&&b.rgb()==VoxelModel.tint(panel.trim()-1)?panel.trim()-1:0;
            for(var f:FACES){
                float u=(f[4]==0?b.w():b.d())/16;
                float v=Math.min(15,(f[5]==0?b.h():b.d())*2);
                float start=material*16+.5f;
                float shade=f[5]<0?.66f:f[4]!=0?.81f:1f;
                int rgb=trim?VoxelTrim.color(panel):b.rgb();
                int row=trim&&f[5]!=0?VoxelTrim.cap(b.tile()):b.tile();
                if(highlight>=0){
                    if(b.part()==highlight)rgb=((rgb&0xfefefe)>>1)+0x326176;
                    else shade*=.73f;
                }
                for(int i=0;i<4;i++){
                    int p=f[i];
                    float x=b.x()+((p&1)==0?0:b.w()),y=b.y()+((p&2)==0?0:b.h()),z=b.z()+((p&4)==0?-offset:b.d()+offset);
                    boolean right=(p&(f[4]==0?1:4))!=0,top=(p&(f[5]==0?2:4))!=0;
                    float texU=trim?(panel.trim()*16+(right?15.5f:.5f))/(16*(VoxelStyle.COLORS+1)):right?u:0;
                    float texV=trim?(row*16+(top?.5f:15.5f))/(16*VoxelTrim.ROWS):(start+(top?v:0))/256f;
                    out.addVertex(matrix,x,y,z).setColor((int)((rgb>>16)*shade),(int)(((rgb>>8)&255)*shade),(int)((rgb&255)*shade),255)
                            .setUv(texU,texV).setOverlay(overlay).setLight(b.rgb()==VoxelModel.CYAN?LightTexture.FULL_BRIGHT:light)
                            .setNormal(matrix,f[4],f[5],f[6]);
                }
            }
        }
    }
    static void preview(GuiGraphics g,Rect r,VoxelStyle style,int solo,float yaw,float pitch,float zoom){
        var view=VoxelView.fit(VoxelView.Bounds.of(VoxelModel.boxes(style),solo),r.x()+r.width()*.5f,r.y()+r.height()*.5f,
                r.width(),r.height(),yaw,pitch,zoom);
        preview(g,view,style,solo,-1);
    }
    static void preview(GuiGraphics g,VoxelView view,VoxelStyle style,int solo,int highlight){
        if(view==null)return;
        float scale=view.scale();
        g.flush();
        var pose=g.pose();pose.pushPose();
        pose.translate(view.x(),view.y(),110);
        pose.scale(scale,-scale,Math.min(scale,1.5f));
        pose.mulPose(Axis.XP.rotation(view.pitch()));pose.mulPose(Axis.YP.rotation(view.yaw()));
        pose.translate(-view.cx(),-view.cy(),-view.cz());
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        draw(pose,buffers,style,solo,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,highlight);
        buffers.endBatch(LAYER);buffers.endBatch(TRIM);pose.popPose();
    }
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,
                                       int light,int overlay){
        pose.pushPose();
        pose.translate(.5,.5,.5);
        boolean hand=context.firstPerson()||context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if(hand){
            pose.mulPose(Axis.YP.rotationDegrees(context.firstPerson()?(context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND?102:78):90));
            pose.translate(.24,.045,0);
        }else if(context==ItemDisplayContext.GUI)pose.mulPose(Axis.ZP.rotationDegrees(27));
        var style=VoxelStyle.read(stack);
        float radius=48;
        if(!hand)for(var b:VoxelModel.boxes(style))radius=Math.max(radius,Math.max(-b.x(),b.x()+b.w()));
        float scale=hand?.015f:.495f/radius;
        pose.scale(scale,scale,scale);
        draw(pose,buffers,style,-1,light,overlay,-1);
        pose.popPose();
    }
}
