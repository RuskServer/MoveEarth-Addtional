package com.ruskserver.moveearth_addtional.compat.emi;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.client.flight.SteamOrdnanceRenderer;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.industry.SteamAge;
import com.ruskserver.moveearth_addtional.industry.Utilities;
import com.ruskserver.moveearth_addtional.industry.AssemblyGuide;
import com.ruskserver.moveearth_addtional.industry.MachineModuleBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Draw baked models only. Never create a preview world, run a block entity or place a block. */
final class AssemblyModel {
    static void draw(GuiGraphics g, AssemblyGuide plan, int x,int y,int w,int h,float yaw,float pitch,
                     float zoom,int layer,boolean formed,float progress,boolean ports,boolean clip,float operation) {
        var pose=g.pose();
        if (clip) g.enableScissor(x,y,x+w,y+h);
        g.flush();
        pose.pushPose();
        try {
            // Keep a fixed camera fit throughout rotation and the port demonstration.
            boolean complex=plan.family().equals("complex");
            int extra=complex || plan.family().equals("forge") || plan.family().equals("press") ? 1 : 0;
            double across=Math.hypot(plan.width(),plan.depth()+extra);
            double vertical=Math.hypot(plan.height(),across);
            if(clip){
                // Frame the default 30° oblique view, reserving space behind the model for pipe stubs.
                // Never refit to the current mouse rotation or construction stage.
                double depth=plan.depth()+2*extra;
                across=Math.hypot(plan.width(),depth);
                double pitch0=Math.toRadians(24);
                vertical=plan.height()*Math.cos(pitch0)
                        +(.5*plan.width()+Math.cos(Math.PI/6)*depth)*Math.sin(pitch0);
            }
            float scale=(float)(.87*Math.min(w/across,h/vertical)*zoom);
            pose.translate(x+w*.5,y+h*.5,180);
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(-plan.width()*.5,-plan.height()*.5,-plan.depth()*.5);
            Lighting.setupFor3DItems();
            if (operation>=0 || (complex && ports)) {
                for (var cell : plan.cells()) {
                    if (cell.port().isEmpty() || cell.pos().getZ()==0) continue;
                    var supply = cell.port().equals("steam")
                            ? SteamAge.PIPE.get().defaultBlockState().setValue(BlockStateProperties.NORTH,true)
                                    .setValue(BlockStateProperties.SOUTH,true)
                            : cell.port().equals("water") ? Utilities.WATER_PIPE.get().defaultBlockState()
                                    .setValue(BlockStateProperties.NORTH,true).setValue(BlockStateProperties.SOUTH,true)
                            : SteamAge.CONVEYOR.get().defaultBlockState();
                    pose.pushPose();
                    pose.translate(cell.pos().getX(),0,plan.depth());
                    model(g,supply,null);
                    pose.popPose();
                }
            }
            if (((formed && !ports) || (complex && ports)) && complete(g,plan,operation)) return;
            int total=0;
            for(var c:plan.cells()) if (c.pos().getY()==layer) total++;
            int index=0;
            for(var c:plan.cells()) {
                var p=c.pos();
                if(layer>=0 && p.getY()>layer) continue;
                float t=p.getY()==layer?Math.clamp(progress*total-index++,0f,1f):1;
                if(t<=0) continue;
                pose.pushPose();
                pose.translate(p.getX(),p.getY()+.45*(1-t),p.getZ());
                var state=formed&&!ports?c.formed():c.state();
                if (state.getBlock() instanceof MachineModuleBlock) {
                    pose.translate(.5,0,.5);
                    pose.mulPose(Axis.YP.rotationDegrees(180-state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
                    pose.translate(-.5,0,-.5);
                }
                if(ports && !c.port().isEmpty()) {
                    state=(c.port().equals("steam")?net.minecraft.world.level.block.Blocks.LIGHT_BLUE_CONCRETE:
                            net.minecraft.world.level.block.Blocks.ORANGE_CONCRETE).defaultBlockState();
                }
                if(!formed || ports || state.getRenderShape()!=net.minecraft.world.level.block.RenderShape.INVISIBLE)
                    model(g,state,null);
                if (state.is(SteamAge.MACHINES.get(
                        SteamAge.Kind.CRUSHER).get())) {
                    model(g,state,"machinery/roll0");
                    model(g,state,"machinery/roll1");
                    if (formed && plan.family().equals("row") && p.getX()==0) model(g,state,"machinery/joint");
                }
                pose.popPose();
            }
        } finally {
            g.flush();
            pose.popPose();
            if (clip) g.disableScissor();
        }
    }

    private static boolean complete(GuiGraphics g,AssemblyGuide plan,float operation) {
        var pose=g.pose();
        var base=plan.cells().getFirst().state();
        if (plan.family().equals("forge") || plan.family().equals("press")) {
            for (var cell:plan.cells()) if (cell.port().equals("steam")) {
                pose.pushPose();
                pose.translate(cell.pos().getX()+.5,0,cell.pos().getZ()+.5);
                pose.mulPose(Axis.YP.rotationDegrees(cell.pos().getZ()==0 ? 90:180));
                pose.translate(-.5,0,-.5);
                model(g,base,"steam_ordnance/steam_socket");
                pose.popPose();
            }
        }
        switch(plan.family()) {
            case "complex" -> {
                pose.translate(plan.width()-1,0,0);
                for(String suffix:new String[]{"_base","","_left","_right","_moving"})
                    model(g,base,"machinery/"+plan.id()+suffix);
            }
            case "press" -> {
                for(String part:new String[]{"shell","needle","indicator"})
                    model(g,base,"steam_ordnance/press_"+part);
                pose.pushPose();
                if(operation>0) pose.translate(0,-.21*(1-Math.cos(operation*Math.PI*4)),0);
                model(g,base,"steam_ordnance/press_head");
                pose.popPose();
            }
            case "forge" -> {
                model(g,base,"steam_ordnance/forge_head");
                pose.pushPose();
                var sample=CannonDesign.DEFAULT;
                var design=new CannonDesign(sample.caliber(),sample.casing(),plan.size(),sample.reinforcement(),
                        sample.action(),sample.feed(),sample.barrels(),sample.profile(),sample.muzzle(),sample.rifling());
                pose.translate(SteamOrdnanceRenderer.carriagePosition(design,operation),0,0);
                model(g,base,"steam_ordnance/forge_carriage");
                model(g,base,"steam_ordnance/forge_tool");
                pose.popPose();
                if(operation>0) SteamOrdnanceRenderer.renderPrinting(design,operation,pose,g.bufferSource(),
                        LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                pose.translate(4,0,0);
                for(int i=0;i<plan.size();i++){
                    model(g,base,"steam_ordnance/forge_bay");
                    pose.translate(1,0,0);
                }
                model(g,base,"steam_ordnance/forge_end");
            }
            case "tank" -> {
                int n=plan.width();
                pose.translate((n-1)*.5,(n-1)*.5,0);
                model(g,base,"accumulator/front"+n);
                pose.pushPose();
                pose.translate(0,0,.15);
                pose.scale(1,1,plan.depth()-.30f);
                model(g,base,"accumulator/body"+n);
                pose.popPose();
                for(int z=1;z<=plan.depth();z++) {
                    pose.translate(0,0,1);
                    model(g,base,"accumulator/"+(z==plan.depth()?"back":"band")+n);
                }
            }
            default -> { return false; }
        }
        return true;
    }

    private static void model(GuiGraphics g,BlockState state,String name) {
        var game=Minecraft.getInstance();
        var renderer=game.getBlockRenderer();
        var baked=name==null?renderer.getBlockModel(state):game.getModelManager().getModel(
                ModelResourceLocation.standalone(MoveEarthEmiPlugin.id("block/"+name)));
        renderer.getModelRenderer().renderModel(g.pose().last(),g.bufferSource().getBuffer(Sheets.cutoutBlockSheet()),
                state,baked,1,1,1,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
    }
}
