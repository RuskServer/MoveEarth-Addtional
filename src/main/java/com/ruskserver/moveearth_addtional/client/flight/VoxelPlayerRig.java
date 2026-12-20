package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import com.ruskserver.moveearth_addtional.item.ModItems;
import java.util.EnumSet;
import java.util.WeakHashMap;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Vector3f;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.client.player.LocalPlayer;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT)
public final class VoxelPlayerRig {
    // Sample once per client tick. Rendering the player in several passes must not advance the pose.
    private static final WeakHashMap<AbstractClientPlayer,VoxelRig.Sprint> RUNS=new WeakHashMap<>();
    private static final WeakHashMap<AbstractClientPlayer,VoxelRig.Gait> GAITS=new WeakHashMap<>();
    private static final WeakHashMap<AbstractClientPlayer,Focus> FOCUS=new WeakHashMap<>();
    private static final class Focus {
        final VoxelRig.Sprint transition=new VoxelRig.Sprint();
        final int slot;
        boolean held=true;
        Focus(int slot){this.slot=slot;}
    }
    private static boolean available(AbstractClientPlayer p){
        var mc=Minecraft.getInstance();
        return mc.player==p&&mc.getCameraEntity()==p&&mc.options.getCameraType().isFirstPerson()
                &&mc.screen==null&&mc.isWindowActive()&&p.isAlive()&&!p.isSprinting()&&active(p);
    }
    // Reserve Use for the display pose before vanilla opens a container or tries the offhand.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void use(InputEvent.InteractionKeyMappingTriggered event){
        if(!event.isUseItem())return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||!mc.options.getCameraType().isFirstPerson()||mc.getCameraEntity()!=p||!active(p))return;
        int slot=p.getInventory().selected;
        var state=FOCUS.get(p);
        if((state==null||!state.held||state.slot!=slot)&&mc.hitResult instanceof BlockHitResult hit
                &&hit.getType()==HitResult.Type.BLOCK&&p.level().getBlockState(hit.getBlockPos()).is(ModBlocks.VOXEL_DESIGN_TABLE.get()))return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if(event.getHand()!=InteractionHand.MAIN_HAND||!available(p))return;
        if(state==null||state.slot!=slot)FOCUS.put(p,new Focus(slot));
        else state.held=true;
    }
    private static float focus(AbstractClientPlayer p,float partial){
        var state=FOCUS.get(p);
        return state!=null&&state.slot==p.getInventory().selected&&available(p)?state.transition.blend(partial):0;
    }
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event){
        if(!event.usedConfiguredFov()||!(event.getCamera().getEntity() instanceof AbstractClientPlayer p))return;
        float amount=focus(p,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if(amount>0)event.setFOV(event.getFOV()*(1-.15*amount));
    }
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof AbstractClientPlayer p))return;
        var state=FOCUS.get(p);
        if(state!=null){
            if(!available(p)||state.slot!=p.getInventory().selected)FOCUS.remove(p);
            else{
                state.held&=Minecraft.getInstance().options.keyUse.isDown();
                state.transition.tick(state.held);
                if(state.transition.finished())FOCUS.remove(p);
            }
        }
        if(active(p))GAITS.computeIfAbsent(p,key->new VoxelRig.Gait()).tick(p.onGround(),p.walkAnimation.speed());
        else GAITS.remove(p);
        boolean running=active(p)&&p.isSprinting()&&!p.isPassenger()&&!p.getAbilities().flying
                &&!p.isCrouching()&&(p.onGround()?p.walkAnimation.speed()>.035f:RUNS.containsKey(p));
        var run=running?RUNS.computeIfAbsent(p,key->new VoxelRig.Sprint()):RUNS.get(p);
        if(run==null)return;
        run.tick(running);
        if(run.finished())RUNS.remove(p);
    }
    private static float stride(AbstractClientPlayer p,float partial){
        var gait=GAITS.get(p);
        return gait==null?0:gait.stride(partial);
    }
    private static float sprint(AbstractClientPlayer p,float partial){
        var run=RUNS.get(p);
        return run==null?0:run.blend(partial);
    }
    private static boolean active(AbstractClientPlayer p){
        return p.isCreative()&&p.getMainHandItem().is(ModItems.VOXEL_PROP.get())&&!p.isInvisible()&&!p.isSpectator()
                &&!p.isSleeping()&&!p.isFallFlying()&&!p.isVisuallySwimming()&&!p.isUsingItem();
    }
    private static boolean slim(AbstractClientPlayer p){return p.getSkin().model()==PlayerSkin.Model.SLIM;}
    private static boolean left(AbstractClientPlayer p){return p.getMainArm()==HumanoidArm.LEFT;}
    private static VoxelRig.Pose third(AbstractClientPlayer p,PlayerModel<?> model,VoxelStyle style){
        float partial=Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return VoxelRig.pose(style,false,left(p),slim(p),p.getOffhandItem().isEmpty(),
                model.crouching?1:0,model.head.xRot,model.head.yRot,model.attackTime,
                sprint(p,partial),stride(p,partial));
    }
    // Vanilla resets visibility and joint angles for each player. Leave occupied offhands alone.
    public static void prepare(AbstractClientPlayer p,PlayerModel<?> model){
        if(!active(p))return;
        var pose=third(p,model,VoxelStyle.read(p.getMainHandItem()));
        poseArm(model,left(p),slim(p),pose.main());
        if(pose.other()!=null)poseArm(model,!left(p),slim(p),pose.other());
    }
    private static void poseArm(PlayerModel<?> model,boolean left,boolean slim,VoxelRig.Arm arm){
        var part=left?model.leftArm:model.rightArm;
        var sleeve=left?model.leftSleeve:model.rightSleeve;
        float lateral=(left?1:-1)*(slim?.5f:1f);
        var pivot=new Vector3f(part.x,part.y,part.z);
        var euler=arm.rotation(pivot,lateral).getEulerAnglesZYX(new Vector3f());
        part.setRotation(euler.x,euler.y,euler.z);
        sleeve.copyFrom(part);
    }
    public static boolean renderThird(AbstractClientPlayer p,PlayerModel<?> model,ItemStack stack,HumanoidArm arm,
                                      PoseStack matrices,MultiBufferSource buffer,int light){
        if(arm!=p.getMainArm()||!stack.is(ModItems.VOXEL_PROP.get())||!active(p))return false;
        var style=VoxelStyle.read(stack);
        var pose=third(p,model,style);
        matrices.pushPose();
        try{
            matrices.scale(1/16f,1/16f,1/16f);
            renderProp(style,pose,matrices,buffer,light);
        }finally{matrices.popPose();}
        return true;
    }
    // Only attenuate vanilla view bob and hand lag. Preserve the camera transform and hurt effects.
    private static void stabilize(PoseStack stack,LocalPlayer p,float tick,float focus){
        var gait=GAITS.get(p);
        float air=gait==null?0:gait.airborne(tick);
        float amount=Math.max(.96f*air,focus*.87f);
        if(amount<=0)return;
        float pitch=(p.getViewXRot(tick)-Mth.lerp(tick,p.xBobO,p.xBob))*.1f;
        float yaw=(p.getViewYRot(tick)-Mth.lerp(tick,p.yBobO,p.yBob))*.1f;
        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
        stack.mulPose(Axis.XP.rotationDegrees(-pitch));
        if(Minecraft.getInstance().options.bobView().get()){
            float phase=-(p.walkDist+(p.walkDist-p.walkDistO)*tick)*Mth.PI;
            float bob=Mth.lerp(tick,p.oBob,p.bob);
            float roll=Mth.sin(phase)*bob*3;
            float tilt=Math.abs(Mth.cos(phase-.2f)*bob)*5;
            stack.mulPose(Axis.XP.rotationDegrees(-tilt));
            stack.mulPose(Axis.ZP.rotationDegrees(-roll));
            stack.translate(-Mth.sin(phase)*bob*.5f*amount,Math.abs(Mth.cos(phase)*bob)*amount,0);
            stack.mulPose(Axis.ZP.rotationDegrees(roll*(1-amount)));
            stack.mulPose(Axis.XP.rotationDegrees(tilt*(1-amount)));
        }
        stack.mulPose(Axis.XP.rotationDegrees(pitch*(1-amount)));
        stack.mulPose(Axis.YP.rotationDegrees(yaw*(1-amount)));
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void firstPerson(RenderHandEvent event){
        if(event.getHand()!=InteractionHand.MAIN_HAND||!event.getItemStack().is(ModItems.VOXEL_PROP.get()))return;
        var p=Minecraft.getInstance().player;
        if(p==null||!active(p))return;
        var style=VoxelStyle.read(event.getItemStack());
        float amount=focus(p,event.getPartialTick());
        float run=sprint(p,event.getPartialTick())*(1-amount);
        var pose=VoxelRig.pose(style,true,left(p),slim(p),p.getOffhandItem().isEmpty(),0,0,0,0,
                run,stride(p,event.getPartialTick()));
        var matrices=event.getPoseStack();
        matrices.pushPose();
        try{
            stabilize(matrices,p,event.getPartialTick(),amount);
            // Attack cooldown drives vanilla equip progress even when the held model never changed.
            matrices.translate(0,-VoxelRig.lowCarry(style,run)/16f,0);
            matrices.scale(-1/16f,-1/16f,1/16f);
            if(amount>0){
                var delta=VoxelRig.focusOffset(style,pose,amount);
                matrices.translate(delta.x,delta.y,delta.z);
            }
            var buffer=event.getMultiBufferSource();
            int light=event.getPackedLight();
            arm(p,left(p),pose.main(),matrices,buffer,light);
            if(pose.other()!=null)arm(p,!left(p),pose.other(),matrices,buffer,light);
            renderProp(style,pose,matrices,buffer,light);
        }finally{matrices.popPose();}
        event.setCanceled(true);
    }
    private static void renderProp(VoxelStyle style,VoxelRig.Pose pose,PoseStack matrices,
                                   MultiBufferSource buffer,int light){
        var origin=pose.origin();var pivot=pose.anchor();
        matrices.translate(origin.x,origin.y,origin.z);
        matrices.mulPose(pose.rotation());
        matrices.scale(pose.scale(),pose.scale(),pose.scale());
        matrices.translate(-pivot.x,-pivot.y,-pivot.z);
        VoxelRenderer.draw(matrices,buffer,style,-1,light,OverlayTexture.NO_OVERLAY,-1);
    }
    private static final ModelPart.Cube[] SKIN=new ModelPart.Cube[8];
    static {
        for(int i=0;i<SKIN.length;i++){
            boolean slim=(i&1)!=0,left=(i&2)!=0,sleeve=(i&4)!=0;
            int u=left?(sleeve?48:32):40;
            int v=left?48:sleeve?32:16;
            float width=slim?3:4,grow=sleeve?.23f:0;
            // One unbroken 12-row skin strip, with the hand end at the model contact.
            SKIN[i]=new ModelPart.Cube(u,v,-width/2,-11,-2,width,12,4,
                    grow,grow,grow,false,64,64,EnumSet.allOf(Direction.class));
        }
    }
    private static void arm(AbstractClientPlayer p,boolean left,VoxelRig.Arm arm,PoseStack matrices,
                            MultiBufferSource buffer,int light){
        int id=(slim(p)?1:0)|(left?2:0);
        var texture=p.getSkin().texture();
        var hand=arm.hand();
        matrices.pushPose();
        try{
            matrices.translate(hand.x,hand.y,hand.z);
            matrices.mulPose(arm.rotation(arm.root(),0));
            matrices.scale(10.8f,16f,10.8f);
            SKIN[id].compile(matrices.last(),buffer.getBuffer(RenderType.entitySolid(texture)),light,OverlayTexture.NO_OVERLAY,-1);
            if(p.isModelPartShown(left?PlayerModelPart.LEFT_SLEEVE:PlayerModelPart.RIGHT_SLEEVE))
                SKIN[id+4].compile(matrices.last(),buffer.getBuffer(RenderType.entityTranslucent(texture)),light,OverlayTexture.NO_OVERLAY,-1);
        }finally{matrices.popPose();}
    }
}
