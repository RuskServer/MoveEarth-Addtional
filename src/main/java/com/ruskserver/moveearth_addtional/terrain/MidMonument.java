package com.ruskserver.moveearth_addtional.terrain;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Only visit loaded MID chunks. Existing terrain and player blocks always win. */
@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class MidMonument {
    private static final List<Supplier<Block>> PALETTE=new ArrayList<>();
    private static final Map<ServerLevel,Map<ChunkPos,Integer>> WORK=new WeakHashMap<>();
    public static void register() {
        for(String name:List.of("basalt","obsidian","iron","edge","jade","flux","heart")){
            int light=switch(name){case "heart","flux"->15;case "jade"->5;default->0;};
            PALETTE.add(ModBlocks.BLOCKS.register("mid_"+name,()->new Block(BlockBehaviour.Properties.of()
                    .strength(-1,3600000).noLootTable().sound(SoundType.METAL).pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((state,world,pos,type)->false).lightLevel(state->light)
                    .emissiveRendering((state,world,pos)->light==15))));
        }
    }
    private record Cell(BlockPos pos,int material){}
    private static class Plan {
        static final Map<ChunkPos,List<Cell>> CELLS=load();
        static Map<ChunkPos,List<Cell>> load(){
            var result=new LinkedHashMap<ChunkPos,List<Cell>>();
            try(var in=new GZIPInputStream(Objects.requireNonNull(MidMonument.class.getResourceAsStream("/moveearth/sky/mid.gz")))){
                byte[] bytes=in.readAllBytes();
                if(bytes.length!=1600000)throw new IOException("Invalid MID dimensions");
                for(int i=0;i<bytes.length;i++){
                    if(bytes[i]==0)continue;
                    var p=new BlockPos(i%100-50,130+i/10000,i/100%100-50);
                    result.computeIfAbsent(new ChunkPos(p),k->new ArrayList<>()).add(new Cell(p,bytes[i]-1));
                }
            }catch(IOException e){throw new IllegalStateException(e);}
            return result;
        }
    }

    private static final BlockPos SPAWN=new BlockPos(24,217,0);

    @SubscribeEvent public static void initialSpawn(net.neoforged.neoforge.event.level.LevelEvent.CreateSpawnPosition event){
        if(event.getLevel() instanceof ServerLevel level && level.dimension()==net.minecraft.world.level.Level.OVERWORLD
                && SkyIslandDensity.isSky(level)){
            event.getSettings().setSpawn(SPAWN,90);
            event.setCanceled(true);
        }
    }

    static void prepareSpawn(ServerLevel level){
        var old=level.getSharedSpawnPos();
        if(!old.equals(SPAWN) && !(old.getX()==0 && old.getZ()==0)
                && !(old.getX()==8 && old.getZ()==8 && old.getY()<130))return;
        // Complete the landing area before the first player can join.
        for(int dz=-1;dz<=0;dz++){
            var key=new ChunkPos(1,dz);
            level.getChunk(key.x,key.z);
            for(var cell:Plan.CELLS.get(key)){
                var pos=cell.pos;
                if(pos.getY()<214 || !level.isEmptyBlock(pos))continue;
                level.setBlock(pos,PALETTE.get(cell.material).get().defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            }
        }
        if(level.isEmptyBlock(SPAWN) && level.isEmptyBlock(SPAWN.above()))
            level.setDefaultSpawnPos(SPAWN,90);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        var level=server.overworld();
        if(!SkyIslandDensity.isSky(level))return;
        var pending=WORK.computeIfAbsent(level,w->{
            Map<ChunkPos,Integer> map=new LinkedHashMap<>();
            Plan.CELLS.keySet().forEach(p->map.put(p,0));
            return map;
        });
        int budget=1024;
        var iter=pending.entrySet().iterator();
        while(iter.hasNext()){
            var entry=iter.next();
            var key=entry.getKey();
            var chunk=level.getChunkSource().getChunkNow(key.x,key.z);
            if(chunk==null)continue;
            var cells=Plan.CELLS.get(key);
            for(int i=entry.getValue();i<cells.size();i++){
                var c=cells.get(i);
                if(chunk.getBlockState(c.pos).isAir() && level.getWorldBorder().isWithinBounds(c.pos))
                    level.setBlock(c.pos,PALETTE.get(c.material).get().defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
                if(--budget==0){entry.setValue(i+1);return;}
            }
            iter.remove();
        }
    }
}
