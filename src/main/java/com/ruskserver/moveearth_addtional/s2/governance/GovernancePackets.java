package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.governance.GovernanceClient;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** A separate optional channel preserves the existing 3.7 base protocol. */
@net.neoforged.fml.common.EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class GovernancePackets {
    public enum Action { PROPOSE, YES, NO, EXECUTE, LEAVE, OFFICE, BUYOUT, AID }
    private static final Map<ServerPlayer, Integer> LAST_REQUEST = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_ACTION = new WeakHashMap<>();
    private static final Map<ServerPlayer,Request> DEFERRED = new WeakHashMap<>();
    private GovernancePackets() { }
    public record Request(int serial, int page, int countries,int filter,int category) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(id("governance_request"));
        static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{
            b.writeVarInt(p.serial);b.writeVarInt(p.page);b.writeVarInt(p.countries);b.writeVarInt(p.filter);b.writeVarInt(p.category);
        },b->new Request(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
        public Type<Request> type(){return TYPE;}
    }
    public record Edit(int serial, Action action, UUID id, CompoundTag input, int page, int countries,int filter,int category) implements CustomPacketPayload {
        public static final Type<Edit> TYPE=new Type<>(GovernancePackets.id("governance_edit"));
        static final StreamCodec<FriendlyByteBuf,Edit> CODEC=StreamCodec.of((b,p)->{
            b.writeVarInt(p.serial);b.writeEnum(p.action);b.writeUUID(p.id);b.writeNbt(p.input);
            b.writeVarInt(p.page);b.writeVarInt(p.countries);b.writeVarInt(p.filter);b.writeVarInt(p.category);
        },b->new Edit(b.readVarInt(),b.readEnum(Action.class),b.readUUID(),
                readInput(b),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
        public Type<Edit> type(){return TYPE;}
    }
    public record Snapshot(int serial, String result, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(id("governance_snapshot"));
        static final StreamCodec<FriendlyByteBuf,Snapshot> CODEC=StreamCodec.of((b,p)->{
            b.writeVarInt(p.serial);b.writeUtf(p.result,32);b.writeNbt(p.data);
        },b->new Snapshot(b.readVarInt(),b.readUtf(32),b.readNbt()));
        public Type<Snapshot> type(){return TYPE;}
    }
    public static void register(PayloadRegistrar registrar){
        var channel=registrar.versioned("4.0-governance-v9").optional();
        channel.playToServer(Request.TYPE,Request.CODEC,(p,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer player){
                if(allow(LAST_REQUEST,player,2)){DEFERRED.remove(player);reply(player,p);}
                else DEFERRED.put(player,p);
            }
        }));
        channel.playToServer(Edit.TYPE,Edit.CODEC,(p,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer player){
                String result=allow(LAST_ACTION,player,10)&&p.input!=null
                        ?GovernanceService.act(player,p.action,p.id,p.input):"busy";
                PacketDistributor.sendToPlayer(player,new Snapshot(p.serial,result,GovernanceService.view(player,p.page,p.countries,p.filter,p.category)));
            }
        }));
        channel.playToClient(Snapshot.TYPE,Snapshot.CODEC,(p,c)->c.enqueueWork(()->GovernanceClient.accept(p)));
    }
    private static void reply(ServerPlayer player,Request request){
        PacketDistributor.sendToPlayer(player,new Snapshot(request.serial,"",GovernanceService.view(player,request.page,request.countries,request.filter,request.category)));
    }
    /** Keep rapid tab changes responsive without calculating several snapshots in the same tick. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void flush(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        var iterator=DEFERRED.entrySet().iterator();
        while(iterator.hasNext()){
            var entry=iterator.next();var player=entry.getKey();
            if(player.server!=event.getServer())continue;
            if(player.hasDisconnected()){iterator.remove();continue;}
            if(allow(LAST_REQUEST,player,2)){var request=entry.getValue();iterator.remove();reply(player,request);}
        }
    }
    private static boolean allow(Map<ServerPlayer,Integer> recent,ServerPlayer player,int ticks){
        int now=player.server.getTickCount();var last=recent.get(player);
        if(last!=null&&now-last<ticks)return false;
        recent.put(player,now);return true;
    }
    private static CompoundTag readInput(FriendlyByteBuf buf){
        var tag=buf.readNbt(NbtAccounter.create(32768));
        if(!(tag instanceof CompoundTag compound))throw new IllegalArgumentException("Expected governance compound");
        return compound;
    }
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,path);}
}
