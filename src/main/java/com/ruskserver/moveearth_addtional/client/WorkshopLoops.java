package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.ModSounds;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.*;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT)
public final class WorkshopLoops {
    private static final int LIMIT=8;
    // Use stable storage coordinates for the key, projected world coordinates for playback.
    private record Cell(int x,int y,int z,String machine){}
    private static final Map<Cell,Source> nearby=new HashMap<>();
    private static final List<Source> ranked=new ArrayList<>();
    private static Level world;
    private static long tick;

    private static final class Source {
        Vec3 center,point;
        String name;
        long last=-1;
        int members;
        double distance;
        Loop loop;
    }

    public static void active(Level level,BlockPos pos,Vec3 center,String name){
        var game=Minecraft.getInstance();
        if(game.level!=level || game.player==null)return;
        changeWorld(level);
        var point=LunarShips.projectBacking(level,center).orElse(center);
        if(point.distanceToSqr(game.player.position())>18*18)return;
        var key=new Cell(pos.getX()>>2,pos.getY()>>2,pos.getZ()>>2,name);
        var source=nearby.computeIfAbsent(key,k->new Source());
        if(source.last!=tick){
            source.last=tick;
            source.name=name;
            source.center=center;
            source.members=1;
        }else source.center=source.center.lerp(center,1.0/++source.members);
    }

    @SubscribeEvent
    public static void update(ClientTickEvent.Post event){
        var game=Minecraft.getInstance();
        changeWorld(game.level);
        if(world==null || game.player==null || game.isPaused())return;
        tick++;
        if(nearby.isEmpty())return;
        var manager=game.getSoundManager();
        boolean audible=game.options.getSoundSourceVolume(SoundSource.BLOCKS)>0
                && game.options.getSoundSourceVolume(SoundSource.MASTER)>0;
        ranked.clear();
        for(var it=nearby.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            var source=entry.getValue();
            var loop=source.loop;
            if(loop!=null && (loop.isStopped() || tick-loop.created>20 && !manager.isActive(loop))){
                manager.stop(loop);
                source.loop=null;
            }
            if(tick-source.last>5 || !audible){
                if(source.loop==null)it.remove();
                else source.loop.target=0;
                continue;
            }
            source.point=LunarShips.projectBacking(world,source.center).orElse(source.center);
            source.distance=source.point.distanceToSqr(game.player.position());
            if(source.distance<16*16)ranked.add(source);
            if(source.loop!=null)source.loop.target=0;
        }
        ranked.sort(Comparator.comparingDouble(s->s.distance-(s.loop!=null?6:0)));
        int count=Math.min(LIMIT,ranked.size());
        float gain=.34f/(float)Math.sqrt(1+.32*Math.max(0,count-1));
        for(int i=0;i<count;i++){
            var s=ranked.get(i);
            if(s.loop==null){
                s.loop=new Loop(s.name,s.point);
                manager.play(s.loop);
            }
            s.loop.position(s.point);
            s.loop.target=gain;
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){changeWorld(null);}

    private static void changeWorld(Level level){
        if(world==level)return;
        var manager=Minecraft.getInstance().getSoundManager();
        for(var s:nearby.values())if(s.loop!=null)manager.stop(s.loop);
        nearby.clear();
        ranked.clear();
        world=level;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        final long created=WorkshopLoops.tick;
        float target;
        Loop(String name,Vec3 point){
            super(ModSounds.WORKSHOP.get(name).get(),SoundSource.BLOCKS,SoundInstance.createUnseededRandom());
            looping=true;
            attenuation=Attenuation.LINEAR;
            volume=.01f;
            position(point);
        }
        void position(Vec3 p){x=p.x;y=p.y;z=p.z;}
        @Override public void tick(){
            volume+=(target-volume)*(target==0?.5f:.35f);
            if(target==0 && volume<.003f)stop();
        }
    }
}
