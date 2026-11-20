package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PlantPackets {
    private PlantPackets() { }
    public enum Action { REFRESH, CAPTURE, DISPATCH, DECLARE, CENTER, CLOSE }
    public record Request(BlockPos pos,Action action,int value,long revision) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"plant_action"));
        public static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{b.writeBlockPos(p.pos);b.writeEnum(p.action);b.writeVarInt(p.value);b.writeLong(p.revision);},b->new Request(b.readBlockPos(),b.readEnum(Action.class),b.readVarInt(),b.readLong()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
        public void handle(IPayloadContext c){c.enqueueWork(()->{if(c.player() instanceof net.minecraft.server.level.ServerPlayer p)PlantService.action(p,this);});}
    }
    public record State(CompoundTag data) implements CustomPacketPayload {
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"plant_state"));
        public static final StreamCodec<FriendlyByteBuf,State> CODEC=StreamCodec.of((b,p)->b.writeNbt(p.data),b->new State(b.readNbt()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
        public void handle(IPayloadContext c){c.enqueueWork(()->com.ruskserver.moveearth_addtional.client.PlantScreen.accept(data));}
    }
    public record Zones(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Zones> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"plant_zones"));
        public static final StreamCodec<FriendlyByteBuf,Zones> CODEC=StreamCodec.of((b,p)->b.writeNbt(p.data),b->new Zones(b.readNbt()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
        public void handle(IPayloadContext c){c.enqueueWork(()->com.ruskserver.moveearth_addtional.client.PlantZoneRenderer.update(data));}
    }
    public static void register(PayloadRegistrar registrar){var r=registrar.versioned("4.0-plant-v1").optional();r.playToServer(Request.TYPE,Request.CODEC,Request::handle);r.playToClient(State.TYPE,State.CODEC,State::handle);r.playToClient(Zones.TYPE,Zones.CODEC,Zones::handle);}
}
