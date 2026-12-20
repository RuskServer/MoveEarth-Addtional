package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import java.util.*;

final class RadiatorClimate {
    private record Sample(long tick,double celsius){}
    private static final Map<ServerLevel,Map<Long,Sample>> CACHE=new WeakHashMap<>();
    private static boolean failed;

    static double factor(double celsius){
        return Math.clamp(1+(20-celsius)*.01,.7,1.3);
    }
    private static double temperature(ServerLevel level,BlockPos pos){
        if(failed || !ModList.get().isLoaded("cold_sweat") || !level.hasChunksAt(pos.offset(-16,0,-16),pos.offset(16,0,16)))return 20;
        var cells=CACHE.computeIfAbsent(level,l->new HashMap<>());
        long key=BlockPos.asLong(pos.getX()>>2,pos.getY()>>2,pos.getZ()>>2);
        long tick=level.getGameTime();
        var old=cells.get(key);
        if(old!=null && tick-old.tick<60)return old.celsius;
        try{
            double c=Bridge.read(level,pos);
            if(!Double.isFinite(c))return 20;
            if(cells.size()>=2048)cells.clear();
            cells.put(key,new Sample(tick,c));
            return c;
        } catch(LinkageError | RuntimeException e){
            failed=true;
            com.mojang.logging.LogUtils.getLogger().warn("Cold Sweat radiator integration disabled",e);
            return 20;
        }
    }
    private static final class Bridge {
        static double read(ServerLevel level,BlockPos pos){
            return com.momosoftworks.coldsweat.api.util.Temperature.convert(
                com.momosoftworks.coldsweat.util.world.WorldHelper.getTemperatureAt(level,pos),
                com.momosoftworks.coldsweat.api.util.Temperature.Units.MC,
                com.momosoftworks.coldsweat.api.util.Temperature.Units.C,true);
        }
    }
    record Reading(int temperature,int outside,int blocked,int cooling){
        int packed(){return outside | blocked<<3 | cooling<<6;}
    }

    static Reading survey(ServerLevel world,BlockPos plate){
        int sky=0,blocked=5;
        double exposure=0;
        var actual=com.ruskserver.lunar.api.LunarShips.projectBacking(world,plate.getCenter()).map(BlockPos::containing).orElse(plate);
        for(var d:Direction.values()){
            if(d==Direction.DOWN)continue;
            var q=plate.relative(d);
            if(!world.hasChunkAt(q)||!world.isEmptyBlock(q))continue;
            var outside=actual.equals(plate)?q:com.ruskserver.lunar.api.LunarShips.projectBacking(world,q.getCenter()).map(BlockPos::containing).orElse(actual);
            if(!world.hasChunkAt(outside)||!world.isEmptyBlock(outside))continue;
            blocked--;
            boolean open=world.canSeeSky(outside)&&world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,outside.getX(),outside.getZ())<=outside.getY();
            if(open)sky++;
            exposure+=open?1:.35;
        }
        double temp=temperature(world,actual);
        return new Reading((int)Math.round(Math.clamp(temp,-999,999)),sky,blocked,(int)Math.round(4*exposure*factor(temp)));
    }
}
