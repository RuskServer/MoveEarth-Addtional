package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CrusherRenderer implements BlockEntityRenderer<SteamMachineEntity> {
    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"block/machinery/"+name));
    }
    private static final ModelResourceLocation LOWER=part("roll0"),UPPER=part("roll1"),JOINT=part("joint"),
            WHEEL=part("wheel"),STEAM=part("steam");
    @SubscribeEvent public static void bake(ModelEvent.RegisterAdditional event) {
        for(var t:SteamComplex.values()){
            event.register(part("complex_"+t.id()));
            event.register(part("complex_"+t.id()+"_moving"));
            for(String suffix:java.util.List.of("_base","_left","_right"))event.register(part("complex_"+t.id()+suffix));
        }
        for(var k:SteamAge.Kind.values())if(k!=SteamAge.Kind.CRUSHER)
            event.register(part("moving_"+k.name().toLowerCase(java.util.Locale.ROOT)));
        event.register(part("moving_turbine_generator"));
        event.register(part("firebox_shutter"));
        for(var part:java.util.List.of(LOWER,UPPER,JOINT,WHEEL,STEAM))event.register(part);
    }
    @SubscribeEvent public static void rows(ModelEvent.ModifyBakingResult event){
        SteamRowModel.install(event,event.getModels().get(JOINT));
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(StoneAge.OVEN.get(),ctx->(be,t,p,b,l,o)->{
            if(!be.hasShutter())return;
            var front=be.getBlockState().getValue(HORIZONTAL_FACING);
            var door=Minecraft.getInstance().getModelManager().getModel(part("firebox_shutter"));
            p.pushPose();
            p.translate(.5,0,.5);
            p.mulPose(Axis.YP.rotationDegrees(180-front.toYRot()));
            int lit=MachineLighting.brighter(l,MachineLighting.sample(be,be.getBlockPos().relative(front),l));
            for(int side:new int[]{-1,1}){
                p.pushPose();
                p.translate(-.5+side*(.125+.24*be.shutter(t)),0,-.5);
                draw(be,door,p,b,lit,o);
                p.popPose();
            }
            p.popPose();
        });
        event.registerBlockEntityRenderer(EarlyElectricalAge.TURBINE_ENTITY.get(),ctx->(be,t,p,b,l,o)->{
            if(be.getBlockState().getValue(LIT)) motion(be,"turbine_generator",t,p,b,l,o);
        });
        event.registerBlockEntityRenderer(SteamAge.ENTITY.get(),ctx->new CrusherRenderer());
        event.registerBlockEntityRenderer(SteamAge.MOUNT.get(),ctx->new MachineModuleRenderer());
    }
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(SteamMachineEntity machine){
        var box=new net.minecraft.world.phys.AABB(machine.getBlockPos());
        return machine.complex()==null?box:box.inflate(machine.complex().size-1);
    }
    @Override public void render(SteamMachineEntity machine,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=machine.getBlockState();
        if(ComplexAssembly.formed(state)){
            var type=machine.complex();
            if(type==null)return;
            var facing=state.getValue(HORIZONTAL_FACING);
            pose.pushPose();
            pose.translate(.5,1-type.size,.5);
            pose.mulPose(Axis.YP.rotationDegrees(180-facing.toYRot()));
            pose.translate(-.5,0,-.5);
            var manager=Minecraft.getInstance().getModelManager();
            String name="complex_"+type.id();
            int lit=MachineLighting.brighter(light,MachineLighting.sample(machine,machine.getBlockPos().relative(facing),light));
            var motion=machine.motion(partial);
            if(motion!=null){
                if(motion.dissolve()<1)
                    originalCells(machine,type,motion.dissolve(),pose,buffers,lit,overlay);
                if(motion.build()>0){
                    for(String suffix:REBUILD_PARTS){
                        var model=manager.getModel(part(name+suffix));
                        draw(machine,Reconstruction.slice(model,type.size,motion.build()),pose,buffers,lit,overlay);
                    }
                }
                Reconstruction.field(pose,buffers,type.size,motion);
                pose.popPose();
                return;
            }
            for(String suffix:FIXED_PARTS)
                draw(machine,manager.getModel(part(name+suffix)),pose,buffers,lit,overlay);
            float phase=state.getValue(LIT)?phase(machine,partial):0;
            double wave=Math.sin(phase),stroke=(1-Math.cos(phase))*.5;
            switch(type){
                case MILL -> pose.translate(0,wave*.016,0);
                case ROLL -> pivot(pose,Axis.XP,0,13,11,(float)(wave*6));
                case WIRE -> pose.translate(0,wave*.045,0);
                case EXTRACT -> pivot(pose,Axis.ZP,20,28,7,(float)Math.toDegrees(phase));
                case SEPARATE -> pose.translate(wave*.055,0,0);
                case ALLOY -> pose.translate(0,wave*.065,0);
                case PRESS -> pose.translate(0,-.23*stroke*stroke,0);
                case LATHE -> pose.translate(.29*wave,0,0);
            }
            draw(machine,manager.getModel(part(name+"_moving")),pose,buffers,lit,overlay);
            pose.popPose();
            return;
        }
        if(!(state.getBlock() instanceof SteamMachineBlock block))return;
        if(block.kind!=SteamAge.Kind.CRUSHER){
            if(state.getValue(LIT))motion(machine,block.kind.name().toLowerCase(java.util.Locale.ROOT),partial,pose,buffers,light,overlay);
            return;
        }
        var level=machine.getLevel();
        if(level==null)return;
        var pos=machine.getBlockPos();
        var front=state.getValue(HORIZONTAL_FACING);
        var left=front.getClockWise();
        var right=front.getCounterClockWise();
        var a=level.getBlockState(pos.relative(left));
        var b=level.getBlockState(pos.relative(right));
        var back=level.getBlockState(pos.relative(front.getOpposite()));
        boolean covered=!ComplexAssembly.formed(b)&&b.is(block)&&b.getValue(HORIZONTAL_FACING)==front;
        boolean drive=MachineModuleBlock.attached(b,MachineModuleBlock.Kind.DRIVE,right,front);
        boolean boosted=drive||MachineModuleBlock.attached(a,MachineModuleBlock.Kind.DRIVE,left,front);
        float angle=state.getValue(LIT)?((level.getGameTime()%360)+partial)*(boosted?16:8):0;
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-front.toYRot()));
        pose.translate(-.5,0,-.5);
        int lit=MachineLighting.brighter(light,MachineLighting.sample(machine,pos.relative(front),light));
        var manager=Minecraft.getInstance().getModelManager();
        rotate(machine,manager.getModel(LOWER),pose,buffers,lit,overlay,6.6,2.05,angle);
        rotate(machine,manager.getModel(UPPER),pose,buffers,lit,overlay,10.2,2.05,-angle);
        if(!covered && !drive) rotate(machine,manager.getModel(WHEEL),pose,buffers,lit,overlay,8,8,angle);
        if(MachineModuleBlock.powerFace(back)!=front.getOpposite()) draw(machine,manager.getModel(STEAM),pose,buffers,lit,overlay);
        pose.popPose();
    }
    private static final String[] FIXED_PARTS={"_base","","_left","_right"};
    private static final String[] REBUILD_PARTS={"_base","","_left","_right","_moving"};

    private static void originalCells(SteamMachineEntity machine,SteamComplex type,float dissolve,PoseStack pose,
                                      MultiBufferSource buffers,int light,int overlay){
        var renderer=Minecraft.getInstance().getBlockRenderer();
        var manager=Minecraft.getInstance().getModelManager();
        int n=type.size;
        pose.pushPose();

        for(int i=0;i<n*n*n;i++){
            // Leave the bottom course standing until the scan reaches it.
            if(dissolve*n>i/(n*n)+.2f+.75f*((i*17+7)%29)/29f)continue;
            var front=machine.getBlockState().getValue(HORIZONTAL_FACING);
            var cell=machine.getBlockPos().relative(front.getCounterClockWise(),i%n)
                    .relative(front.getOpposite(),i/n%n).below(i/(n*n));
            var block=machine.getLevel().getBlockState(cell).getBlock();
            var kind=block instanceof SteamMachineBlock unit ? unit.kind : null;
            pose.pushPose();
            pose.translate(-(i%n),n-1-i/(n*n),i/n%n);
            draw(machine,renderer.getBlockModel(block.defaultBlockState()),pose,buffers,light,overlay);
            if(kind==SteamAge.Kind.CRUSHER){
                draw(machine,manager.getModel(LOWER),pose,buffers,light,overlay);
                draw(machine,manager.getModel(UPPER),pose,buffers,light,overlay);
                draw(machine,manager.getModel(WHEEL),pose,buffers,light,overlay);
                draw(machine,manager.getModel(STEAM),pose,buffers,light,overlay);
            }
            pose.popPose();
        }
        pose.popPose();
    }
    private static float phase(BlockEntity be,float partial){
        return (float)((Math.floorMod(be.getLevel().getGameTime()+be.getBlockPos().asLong(),20)+partial)*Math.PI/10);
    }
    private static void pivot(PoseStack p,Axis axis,double x,double y,double z,float angle){
        p.translate(x/16,y/16,z/16);
        p.mulPose(axis.rotationDegrees(angle));
        p.translate(-x/16,-y/16,-z/16);
    }
    private static void motion(BlockEntity be,String name,float partial,PoseStack p,MultiBufferSource b,int light,int overlay){
        float phase=phase(be,partial);
        float angle=(float)Math.toDegrees(phase);
        double wave=Math.sin(phase),stroke=(1-Math.cos(phase))*.5;
        var front=be.getBlockState().getValue(HORIZONTAL_FACING);
        p.pushPose();
        p.translate(.5,0,.5);
        p.mulPose(Axis.YP.rotationDegrees(180-front.toYRot()));
        p.translate(-.5,0,-.5);
        switch(name){
            case "turbine_generator" -> pivot(p,Axis.ZP,8,7.5,0,angle*2);
            case "washer" -> pivot(p,Axis.ZP,8,7.5,0,(float)(wave*19));
            case "compressor" -> p.translate(0,.065*(1-stroke*stroke),0);
            case "mixer" -> p.translate(wave*.045,0,0);
            case "fuel_filler" -> p.translate(0,-.1*stroke,0);
            default -> p.translate(0,.025*Math.sin(phase*3),0);
        }
        draw(be,Minecraft.getInstance().getModelManager().getModel(part("moving_"+name)),p,b,
                MachineLighting.brighter(light,MachineLighting.sample(be,be.getBlockPos().relative(front),light)),overlay);
        p.popPose();
    }
    private static void rotate(BlockEntity be,BakedModel model,PoseStack pose,MultiBufferSource buffers,int light,int overlay,double y,double z,float angle) {
        pose.pushPose();
        pose.translate(0,y/16,z/16);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(0,-y/16,-z/16);
        draw(be,model,pose,buffers,light,overlay);
        pose.popPose();
    }
    static void draw(BlockEntity be,BakedModel model,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()),be.getBlockState(),model,1,1,1,light,overlay);
    }
}
