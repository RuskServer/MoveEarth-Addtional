package com.ruskserver.moveearth_addtional.terrainlod;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerrainLodCellsPacket;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapSurface;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Overworld only. Every source is either an already loaded chunk or read-only region data. */
@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class TerrainLodSampler {
    private static final int IN_FLIGHT=24, MAX_CACHE=65536;
    private static final long[] MISS=new long[0];
    private static State current;
    private record Sample(long[] cells,long retry) {}
    private record Request(ChunkPos pos,CompletableFuture<long[]> future,boolean disk) {}
    private static final class Viewer {
        int cursor;
        ChunkPos origin;
        final LinkedHashMap<Long,Boolean> sent=new LinkedHashMap<>();
        final LinkedHashSet<Long> waiting=new LinkedHashSet<>();
    }
    private static final class State {
        final ServerLevel level;
        final LodStore store;
        final ExecutorService io=Executors.newSingleThreadExecutor(r->Thread.ofPlatform().daemon().name("MoveEarth distant terrain").unstarted(r));
        final Map<UUID,Viewer> viewers=new HashMap<>();
        final LinkedHashMap<Long,Sample> cache=new LinkedHashMap<>(1024,.75f,true);
        final LinkedHashSet<Long> dirty=new LinkedHashSet<>();
        final Map<Long,Request> pending=new LinkedHashMap<>();
        final Map<Long,long[]> writes=new LinkedHashMap<>();
        CompletableFuture<Void> writing;
        int turn;
        State(ServerLevel level) {
            this.level=level;
            store=new LodStore(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/moveearth_lod_v4"));
        }
        void cache(long key,long[] cells,long now,boolean persist) {
            var old=cache.put(key,new Sample(cells,now+600));
            if(cache.size()>MAX_CACHE) cache.pollFirstEntry();
            if(cells==MISS || old!=null && Arrays.equals(old.cells,cells)) return;
            if(persist) {
                writes.put(key,cells);
                if(writes.size()>8192) writes.remove(writes.keySet().iterator().next());
            }
            for(var viewer:viewers.values()) {
                if(viewer.sent.remove(key)!=null && viewer.waiting.size()<256) viewer.waiting.add(key);
            }
        }
        void flush() {
            if(writes.isEmpty() || writing!=null && !writing.isDone()) return;
            var batch=new LinkedHashMap<Long,long[]>();
            var it=writes.entrySet().iterator();
            while(it.hasNext() && batch.size()<32) {
                var e=it.next(); batch.put(e.getKey(),e.getValue()); it.remove();
            }
            writing=CompletableFuture.runAsync(()->write(batch),io);
        }
        void write(Map<Long,long[]> batch) {
            try {
                for(var e:batch.entrySet()) store.write(new ChunkPos(e.getKey()),e.getValue());
            } catch(IOException error) { Moveearth_addtional.LOGGER.warn("Terrain cache write failed",error); }
        }
    }

    private static State state(ServerLevel level) {
        if(current==null) current=new State(level);
        return current;
    }

    public static void changed(ServerLevel level,ChunkPos p) {
        if(!level.getServer().isSameThread() || level.dimension()!=Level.OVERWORLD || !TerrainLodConfig.enabled()
                || VehicleSpace.isBackingChunk(level,p.x,p.z)) return;
        var s=state(level);
        if(s.dirty.add(p.toLong()) && s.dirty.size()>8192) s.dirty.removeFirst();
    }

    /** Called on the server thread; the map's existing worker supplies the saved NBT. */
    public static LodStore premap(ServerLevel level) {
        return level.dimension()==Level.OVERWORLD && TerrainLodConfig.enabled()?state(level).store:null;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if(!TerrainLodConfig.enabled()) return;
        var level=event.getServer().overworld();
        var s=state(level);
        long deadline=System.nanoTime()+TerrainLodConfig.budgetMicros()*1000L;
        long now=event.getServer().getTickCount();
        int min=level.getMinBuildHeight(),height=level.getHeight();
        var players=level.players();
        s.viewers.keySet().removeIf(id->level.getPlayerByUUID(id)==null);
        s.flush();
        for(var request:List.copyOf(s.pending.values())) {
            if(System.nanoTime()>=deadline) break;
            if(!request.future.isDone()) continue;
            var pos=request.pos;
            long key=pos.toLong();
            s.pending.remove(key);
            if(s.dirty.contains(key)) continue;
            try {
                var cells=request.future.join();
                if(request.disk && cells==null) {
                    var read=level.getChunkSource().chunkMap.read(pos).thenApplyAsync(tag->
                            tag.map(nbt->WorldMapSurface.lodSaved(nbt,pos,min,height)).orElse(MISS),s.io);
                    s.pending.put(key,new Request(pos,read,false));
                } else s.cache(key,cells,now,!request.disk);
            } catch(RuntimeException failure) {
                s.cache(key,MISS,now,false);
                Moveearth_addtional.LOGGER.debug("Terrain read failed at {}",pos,failure);
            }
        }
        long liveDeadline=System.nanoTime()+Math.max(0,deadline-System.nanoTime())/2;
        for(int n=0;n<8 && !s.dirty.isEmpty() && System.nanoTime()<liveDeadline;n++) {
            long key=s.dirty.removeFirst();
            var pos=new ChunkPos(key);
            var chunk=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(chunk==null) {
                if(s.pending.size()>=IN_FLIGHT) { s.dirty.add(key); continue; }
                if(s.pending.containsKey(key)) { s.dirty.add(key); continue; }
                s.pending.put(key,new Request(pos,CompletableFuture.completedFuture(null),true));
            } else {
                if(s.pending.containsKey(key)) { s.dirty.add(key); continue; }
                s.cache(key,WorldMapSurface.lodLive(chunk),now,true);
            }
        }
        int radius=(TerrainLodConfig.radiusBlocks()+15)/16;
        int first=s.turn++;
        for(int i=0;i<players.size() && System.nanoTime()<deadline;i++) {
            var player=players.get(Math.floorMod(first+i,players.size()));
            if(player.connection.hasChannel(S2C_TerrainLodCellsPacket.TYPE)
                    || player.connection.hasChannel(S2C_TerrainLodCellsPacket.Legacy.TYPE)) visit(s,player,radius,deadline,now);
        }
    }

    // Constant-work spiral, starting near the viewer, with no per-player radius-sized allocation.
    static ChunkPos offset(int index) {
        if(index==0) return new ChunkPos(0,0);
        int ring=(int)Math.floor((Math.sqrt(index)+1)/2),side=2*ring;
        int i=index-(side-1)*(side-1);
        return switch(i/side) {
            case 0 -> new ChunkPos(i-ring,-ring);
            case 1 -> new ChunkPos(ring,i-side-ring);
            case 2 -> new ChunkPos(ring-(i-2*side),ring);
            default -> new ChunkPos(-ring,ring-(i-3*side));
        };
    }

    private static void visit(State s,ServerPlayer player,int radius,long deadline,long now) {
        var view=s.viewers.computeIfAbsent(player.getUUID(),k->new Viewer());
        var center=player.chunkPosition();
        if(view.origin==null || view.origin.getChessboardDistance(center)>radius) {
            view.origin=center; view.cursor=0; view.waiting.clear(); view.sent.clear();
        }
        int width=radius*2+1;
        for(int i=0;i<128 && view.waiting.size()<256 && System.nanoTime()<deadline;i++) {
            if(view.cursor>=width*width) view.cursor=0;
            var off=offset(view.cursor);
            if(off.x*off.x+off.z*off.z>radius*radius) {view.cursor++;continue;}
            var pos=new ChunkPos(center.x+off.x,center.z+off.z);
            long key=pos.toLong();
            var sample=s.cache.get(key);
            if(view.sent.containsKey(key) || sample!=null && sample.cells==MISS && now<sample.retry
                    || !s.level.getWorldBorder().isWithinBounds(pos) || VehicleSpace.isBackingChunk(s.level,pos.x,pos.z)) {
                view.cursor++; continue;
            }
            if(sample==null || sample.cells==MISS) {
                if(!s.pending.containsKey(key)) {
                    if(s.pending.size()>=IN_FLIGHT) break;
                    s.pending.put(key,new Request(pos,CompletableFuture.supplyAsync(()->{
                        try { return s.store.read(pos); } catch(IOException ex) { return null; }
                    },s.io),true));
                }
            }
            view.waiting.add(key);
            view.cursor++;
            if(view.waiting.size()>=256) break;
        }
        var it=view.waiting.iterator();
        for(int count=0;it.hasNext() && count<16 && System.nanoTime()<deadline;) {
            long key=it.next();
            if(s.pending.containsKey(key) || s.dirty.contains(key)) continue;
            it.remove();
            var sample=s.cache.get(key);
            if(sample==null || sample.cells==MISS) continue;
            var pos=new ChunkPos(key);
            if(Math.abs(pos.x-center.x)>radius || Math.abs(pos.z-center.z)>radius) continue;
            var packet=new S2C_TerrainLodCellsPacket(s.level.dimension().location(),pos.x,pos.z,sample.cells);
            if(player.connection.hasChannel(S2C_TerrainLodCellsPacket.TYPE)) PacketDistributor.sendToPlayer(player,packet);
            else PacketDistributor.sendToPlayer(player,new S2C_TerrainLodCellsPacket.Legacy(packet));
            view.sent.put(key,true);
            count++;
        }
        for(int i=0;i<64 && !view.sent.isEmpty();i++) {
            long key=view.sent.pollFirstEntry().getKey();
            var pos=new ChunkPos(key);
            if(Math.abs(pos.x-center.x)<=radius+4 && Math.abs(pos.z-center.z)<=radius+4) view.sent.put(key,true);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        var s=current;
        current=null;
        if(s==null) return;
        s.io.execute(()->s.write(s.writes));
        s.io.shutdown();
        try { if(!s.io.awaitTermination(5,TimeUnit.SECONDS)) s.io.shutdownNow(); }
        catch(InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
