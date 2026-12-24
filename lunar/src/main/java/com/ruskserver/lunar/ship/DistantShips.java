package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.LunarConfig;
import com.ruskserver.lunar.network.ShipPackets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Independent display stream. Never restore a circuit, subscribe to tiles or wake physics here. */
final class DistantShips {
    private record Cached(ShipLayout layout,long[] corners) {}
    private record Sent(long[] corners,long tick) {}
    private final Map<Integer,Cached> live=new HashMap<>();
    private final Map<ServerPlayer,Map<Integer,Sent>> viewers=new WeakHashMap<>();

    static long[] outline(Collection<BlockPos> blocks) {
        var bins=new HashMap<BlockPos,int[]>();
        for(var p:blocks) {
            var key=new BlockPos(p.getX()>>1,p.getY()>>1,p.getZ()>>1);
            var box=bins.computeIfAbsent(key,k->new int[]{p.getX(),p.getY(),p.getZ(),p.getX(),p.getY(),p.getZ()});
            for(var axis:net.minecraft.core.Direction.Axis.values()) {
                int i=axis.ordinal(),v=p.get(axis);
                box[i]=Math.min(box[i],v);
                box[i+3]=Math.max(box[i+3],v);
            }
        }
        var out=new long[Math.min(blocks.size(),bins.size()*2)];
        int n=0;
        for(var b:bins.values()) {
            long a=BlockPos.asLong(b[0],b[1],b[2]), z=BlockPos.asLong(b[3],b[4],b[5]);
            out[n++]=a;
            if(a!=z) out[n++]=z;
        }
        return Arrays.copyOf(out,n);
    }

    void remember(LunarShipData data,ServerShip ship) {
        int slot=ship.circuit.slot();
        var cached=live.get(slot);
        if(cached!=null && cached.layout==ship.layout) return;
        var corners=outline(ship.layout.blocks().keySet());
        live.put(slot,new Cached(ship.layout,corners));
        data.outlines.put(slot,corners);
        data.setDirty();
    }

    void tick(ServerLevel level,LunarShipData data) {
        long now=level.getGameTime();
        if(now%4!=0) return;
        var active=new HashMap<Integer,ServerShip>();
        for(var body:ShipServer.ships(level)) {
            if(body.save==null) continue;
            remember(data,body);
            active.put(body.circuit.slot(),body);
        }
        live.keySet().retainAll(active.keySet());
        viewers.keySet().removeIf(p->p.isRemoved() || p.serverLevel()!=level);
        int radius=LunarConfig.farShipRange();
        if(level.players().isEmpty()) return;
        var saved=data.ships();
        for(var player:level.players()) {
            if(!player.connection.hasChannel(ShipPackets.Silhouette.TYPE)) continue;
            var known=viewers.computeIfAbsent(player,p->new HashMap<>());
            var visible=new HashSet<Integer>();
            int bytes=0;
            for(var entry:saved) {
                int slot=entry.slot();
                var body=active.get(slot);
                if(radius==0 || body!=null && body.sentLayouts.containsKey(player)) continue;
                var shape=data.outlines.get(slot);
                if(shape==null || shape.length==0) continue;
                var bounds=body==null?entry.worldBounds():body.pose.worldBounds(body.layout.bounds());
                if (bounds.maxY <= level.getMinBuildHeight() && !ShipResidency.nearVoidHull(player.position(), bounds, known.containsKey(slot))) continue;
                if(bounds.distanceToSqr(player.position())>(double)radius*radius) continue;
                visible.add(slot);
                var old=known.get(slot);
                boolean changed=old==null || old.corners!=shape || now-old.tick>=200;
                if(changed && bytes>=65536) continue;
                if(!changed && body==null && now%40!=0) continue;
                var pose=body==null?entry.pose():body.pose;
                PacketDistributor.sendToPlayer(player,new ShipPackets.Silhouette(level.dimension().location(),slot,
                        pose,changed?shape:EMPTY));
                if(changed) {
                    bytes+=8*shape.length;
                    known.put(slot,new Sent(shape,now));
                }
            }
            known.keySet().removeIf(slot->{
                if(visible.contains(slot)) return false;
                PacketDistributor.sendToPlayer(player,new ShipPackets.Silhouette(level.dimension().location(),slot,null,EMPTY));
                return true;
            });
        }
    }
    private static final long[] EMPTY=new long[0];
}
