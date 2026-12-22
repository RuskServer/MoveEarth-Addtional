package com.ruskserver.moveearth_addtional.flight;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Preview requests only identify the aimed face. Placement always recomputes the plan. */
public final class WandPreview {
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();

    public record Aim(BlockPos source,Direction face,InteractionHand hand) implements CustomPacketPayload {
        public static final Type<Aim> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("moveearth_addtional","wand_aim"));
        static final StreamCodec<FriendlyByteBuf,Aim> CODEC=StreamCodec.of((b,a)->{
            b.writeBlockPos(a.source).writeEnum(a.face).writeEnum(a.hand);
        },b->new Aim(b.readBlockPos(),b.readEnum(Direction.class),b.readEnum(InteractionHand.class)));
        @Override public Type<Aim> type() {return TYPE;}
    }

    public record Cell(BlockPos pos,BlockState state,boolean ready) {}
    public record View(Aim aim,ResourceLocation dimension,int available,int required,List<Cell> cells)
            implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("moveearth_addtional","wand_view"));
        static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((b,v)->{
            Aim.CODEC.encode(b,v.aim);
            b.writeResourceLocation(v.dimension).writeVarInt(v.available).writeVarInt(v.required).writeByte(v.cells.size());
            for(var c:v.cells) b.writeBlockPos(c.pos).writeVarInt(Block.getId(c.state)).writeBoolean(c.ready);
        },b->{
            var aim=Aim.CODEC.decode(b);
            var dimension=b.readResourceLocation();
            int available=b.readVarInt(),required=b.readVarInt(),n=b.readUnsignedByte();
            if(n>64) throw new IllegalArgumentException("Oversized wand preview");
            var cells=new ArrayList<Cell>(n);
            for(int i=0;i<n;i++) cells.add(new Cell(b.readBlockPos(),Block.stateById(b.readVarInt()),b.readBoolean()));
            return new View(aim,dimension,available,required,List.copyOf(cells));
        });
        @Override public Type<View> type() {return TYPE;}
    }

    static void register(PayloadRegistrar registrar) {
        var channel=registrar.versioned("wand-preview-v1").optional();
        channel.playToClient(View.TYPE,View.CODEC,(v,ctx)->ctx.enqueueWork(()->
                com.ruskserver.moveearth_addtional.client.flight.WandOverlay.update(v)));
        channel.playToServer(Aim.TYPE,Aim.CODEC,(a,ctx)->ctx.enqueueWork(()->{
            if (!(ctx.player() instanceof ServerPlayer player)
                    || !(player.getItemInHand(a.hand).getItem() instanceof BuildersWand)
                    || !player.connection.hasChannel(View.TYPE)) return;
            long now=player.serverLevel().getGameTime();
            if (Objects.equals(LAST.put(player,now),now)) return;
            var plan=BuildersWand.preview(player,a);
            var cells=new ArrayList<Cell>();
            if (plan!=null) plan.candidates.forEach((pos,state)->
                    cells.add(new Cell(pos,state,!plan.denied && plan.pieces.containsKey(pos))));
            ctx.reply(new View(a,player.level().dimension().location(),plan==null?0:plan.available,
                    plan==null?0:plan.required,cells));
        }));
    }
}
