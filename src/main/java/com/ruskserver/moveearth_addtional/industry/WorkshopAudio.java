package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.sounds.SoundSource;

final class WorkshopAudio {
    static void transition(BlockEntity entity,String event){
        transition(entity,event,1f);
    }
    static void transition(BlockEntity entity,String event,float gain){
        if(!(entity.getLevel() instanceof net.minecraft.server.level.ServerLevel world))return;
        if(!(entity instanceof SteamMachineEntity || entity instanceof CokeOvenEntity ||
                entity instanceof SteamTurbineEntity || entity instanceof OrdnanceEntity))return;
        var state=entity.getBlockState();
        var front=state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING);
        if(front.isEmpty())return;
        var p=entity.getBlockPos().getCenter().relative(front.get(),.57);
        if(entity instanceof SteamMachineEntity m && m.complex()!=null){
            double offset=(m.complex().size-1)*.5;
            p=p.relative(front.get().getCounterClockWise(),offset).add(0,-offset,0);
        }
        var point=com.ruskserver.lunar.api.LunarShips.projectBacking(world,p).orElse(p);
        if(world.getNearestPlayer(point.x,point.y,point.z,20,false)==null)return;
        world.playSound(null,point.x,point.y,point.z,ModSounds.WORKSHOP.get(event).get(),SoundSource.BLOCKS,.32f*gain,1);
        if(event.equals("vent") || event.equals("release") || event.equals("jam"))
            world.sendParticles(event.equals("jam")?net.minecraft.core.particles.ParticleTypes.SMOKE:
                    net.minecraft.core.particles.ParticleTypes.CLOUD,point.x,point.y,point.z,4,.10,.06,.10,.018);
    }
    static void tick(Level level,BlockPos pos,BlockState state,BlockEntity entity){
        if(entity instanceof CokeOvenEntity door)door.moveShutter();
        long time=level.getGameTime();
        if(Math.floorMod(time+(pos.getX()>>2)+3*(pos.getZ()>>2)+(pos.getY()>>2),4)!=0)return;
        String name;
        if(entity instanceof CokeOvenEntity oven){
            if(!oven.burning())return;
            name=oven.blastFurnace()?"blast":"coke";
        }else if(entity instanceof OrdnanceEntity press){
            if(!press.running())return;
            name=press.forge()?"forge":"shell";
        }else{
            if(!state.getValue(BlockStateProperties.LIT))return;
            if(entity instanceof SteamMachineEntity m){
                name=m.complex()==null?m.kind().name().toLowerCase(java.util.Locale.ROOT):m.complex().id();
            }else name="turbine_generator";
        }
        var center=pos.getCenter();
        if(entity instanceof SteamMachineEntity m && m.complex()!=null){
            double half=(m.complex().size-1)*.5;
            var front=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            center=center.relative(front.getCounterClockWise(),half).relative(front.getOpposite(),half).add(0,-half,0);
        }
        if(level.isClientSide())com.ruskserver.moveearth_addtional.client.WorkshopLoops.active(level,pos,center,name);
    }
}
