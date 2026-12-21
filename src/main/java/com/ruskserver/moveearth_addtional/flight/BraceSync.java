package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import net.minecraft.core.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.*;

@EventBusSubscriber(modid="moveearth_addtional")
public final class BraceSync {
    public record View(ResourceLocation dimension,List<Brace> links, Brace.End start, boolean steel) implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("moveearth_addtional","braces"));
        @Override public Type<View> type(){return TYPE;}
    }
    private static void write(FriendlyByteBuf buf,Brace.End e) {
        buf.writeBlockPos(e.pos());
        buf.writeByte(e.face().get3DDataValue());
        buf.writeFloat((float)e.offset().x).writeFloat((float)e.offset().y).writeFloat((float)e.offset().z);
    }
    private static Brace.End read(FriendlyByteBuf b) {
        return new Brace.End(b.readBlockPos(),Direction.from3DDataValue(b.readByte()),new Vec3(b.readFloat(),b.readFloat(),b.readFloat()));
    }
    public record Join(BlockPos first, BlockPos last, int step) implements CustomPacketPayload {
        static final Type<Join> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("moveearth_addtional","brace_joint"));
        @Override public Type<Join> type(){return TYPE;}
    }
    static void register(PayloadRegistrar registrar) {
        var reg=registrar.versioned("brace-joints-v1");
        StreamCodec<FriendlyByteBuf,Join> join=StreamCodec.of((b,j)->{
            b.writeBlockPos(j.first).writeBlockPos(j.last).writeByte(j.step);
        },b->new Join(b.readBlockPos(),b.readBlockPos(),b.readUnsignedByte()));
        reg.playToServer(Join.TYPE,join,(j,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer player) BraceItem.join(player,j);
        }));
        StreamCodec<FriendlyByteBuf,View> codec=StreamCodec.of((b,v)->{
            b.writeResourceLocation(v.dimension);
            b.writeCollection(v.links,(buf,l)->{write(buf,l.a());write(buf,l.b());buf.writeBoolean(l.steel());
                buf.writeByte(l.step());
                if(l.branch())write(buf,l.far());});
            b.writeNullable(v.start,BraceSync::write);
            b.writeBoolean(v.steel);
        },b->new View(b.readResourceLocation(),b.readList(buf->{
            var a=read(buf);var end=read(buf);boolean steel=buf.readBoolean();int step=buf.readUnsignedByte();
            return new Brace(a,end,steel,step==0?null:read(buf),step);
        }),
                b.readNullable(BraceSync::read),b.readBoolean()));
        reg.playToClient(View.TYPE,codec,(v,c)->c.enqueueWork(()->com.ruskserver.moveearth_addtional.client.flight.BraceRenderer.receive(v)));
    }
    private static final Map<ServerPlayer,View> last=new WeakHashMap<>();
    // Project a moving endpoint once per sweep, independent of the number of observers.
    private record Nearby(Brace brace, Vec3 point) {}
    private static long sector(int x, int z) { return ChunkPos.asLong(x, z); }
    private static int cell(double coordinate) { return (int)Math.floor(coordinate / 144); }
    private static Map<Long,List<Nearby>> visible(ServerLevel w, BraceData data) {
        Map<Long,List<Nearby>> map=new HashMap<>();
        for (var link:data.links) {
            var brace=link.brace();
            var point=brace.a().pos().getCenter();
            if (link.ship()!=null) {
                point=com.ruskserver.lunar.api.LunarShips.projectBacking(w,point).orElse(null);
                if (point==null) continue;
            }
            map.computeIfAbsent(sector(cell(point.x),cell(point.z)), k->new ArrayList<>()).add(new Nearby(brace,point));
        }
        return map;
    }
    static void refresh(ServerPlayer p) {
        refresh(p,visible(p.serverLevel(),BraceData.get(p.serverLevel())));
    }
    private static void refresh(ServerPlayer p, Map<Long,List<Nearby>> map) {
        var w=p.serverLevel();
        var start=BraceItem.current(p);
        if (map.isEmpty() && start==null && !last.containsKey(p)) return;
        var links=new ArrayList<Brace>();
        var center=VehicleSpace.worldPosition(p);
        int x=cell(center.x), z=cell(center.z);
        for(int i=x-1;i<=x+1;i++) for(int j=z-1;j<=z+1;j++) {
            var entries=map.get(sector(i,j));
            if(entries==null) continue;
            for(var entry:entries) if (links.size()<4096 && center.distanceToSqr(entry.point)<144*144)
                links.add(entry.brace);
        }
        var view=new View(w.dimension().location(),links,start==null?null:start.end(),start!=null && start.steel());
        if (!view.equals(last.get(p)) && p.connection.hasChannel(View.TYPE)) {
            PacketDistributor.sendToPlayer(p,view);
            if (links.isEmpty() && start==null) last.remove(p);
            else last.put(p,view);
        }
    }
    @SubscribeEvent static void heldItem(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer p && BraceItem.starts.containsKey(p) && BraceItem.current(p)==null)
            refresh(p);
    }
    @SubscribeEvent static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){BraceItem.starts.remove(p);last.remove(p);}
    }
    @SubscribeEvent static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel w) || w.getGameTime()%10!=0) return;
        var data=BraceData.get(w);
        List<BraceData.Link> invalid=null;
        for (var l:data.links) if (!BraceData.valid(w,l)) {
            if (invalid==null) invalid=new ArrayList<>();
            invalid.add(l);
        }
        if (invalid!=null) invalid.forEach(data::remove);
        if (w.players().isEmpty()) return;
        var map=visible(w,data);
        for (var player:w.players()) refresh(player,map);
    }
}
