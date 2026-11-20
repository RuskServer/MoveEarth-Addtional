package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.UUID;

public final class ShipyardPackets {
    private ShipyardPackets() { }
    public enum Action { REFRESH, NEW, EDIT, SAVE, EXIT, SELECT, PLACE, BREAK, QUOTE, BUILD }
    public record Request(BlockPos bench, Action action, UUID design, String text, long quote) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"shipyard_action"));
        public static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{b.writeBlockPos(p.bench);b.writeEnum(p.action);b.writeUUID(p.design);b.writeUtf(p.text,64);b.writeLong(p.quote);},
                b->new Request(b.readBlockPos(),b.readEnum(Action.class),b.readUUID(),b.readUtf(64),b.readLong()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
        public void handle(IPayloadContext c){c.enqueueWork(()->{if(c.player() instanceof net.minecraft.server.level.ServerPlayer p)ShipyardService.action(p,this);});}
    }
    public record State(CompoundTag data) implements CustomPacketPayload {
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"shipyard_state"));
        public static final StreamCodec<FriendlyByteBuf,State> CODEC=StreamCodec.of((b,p)->b.writeNbt(p.data),b->new State(b.readNbt()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
        public void handle(IPayloadContext c){c.enqueueWork(()->com.ruskserver.moveearth_addtional.client.shipyard.ShipyardClient.state(data));}
    }
    public static void register(PayloadRegistrar r) {
        var v=r.versioned("4.0-shipyard-v1").optional();
        v.playToServer(Request.TYPE,Request.CODEC,Request::handle);v.playToClient(State.TYPE,State.CODEC,State::handle);
    }
}
