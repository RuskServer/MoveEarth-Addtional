package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController.Frame;
import com.ruskserver.moveearth_addtional.item.ModItems;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class StressGoggles extends Item implements Equipable {
    public StressGoggles() { super(new Properties().stacksTo(1)); }
    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }
    @Override public EquipmentSlot getEquipmentSlot(ItemStack stack) { return EquipmentSlot.HEAD; }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        return swapWithEquipmentSlot(this,level,player,hand);
    }

    public static boolean worn(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STRESS_GOGGLES.get());
    }

    public record Hotspot(BlockPos cell,int percent) {}
    public record Scan(ResourceLocation dimension,BlockPos anchor,int generation,List<Hotspot> points)
            implements CustomPacketPayload {
        static final Type<Scan> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("moveearth_addtional","stress_scan"));
        static final StreamCodec<FriendlyByteBuf,Scan> CODEC=StreamCodec.of((b,s)->{
            b.writeResourceLocation(s.dimension).writeBlockPos(s.anchor).writeVarInt(s.generation);
            b.writeByte(s.points.size());
            for (var p:s.points) b.writeBlockPos(p.cell).writeByte(p.percent);
        },b->{
            var dimension=b.readResourceLocation();
            var anchor=b.readBlockPos();
            int generation=b.readVarInt(), count=b.readUnsignedByte();
            if (count>48) throw new IllegalArgumentException("Too many stress points");
            var points=new ArrayList<Hotspot>(count);
            for(int i=0;i<count;i++) points.add(new Hotspot(b.readBlockPos(),b.readUnsignedByte()));
            return new Scan(dimension,anchor,generation,List.copyOf(points));
        });
        @Override public Type<Scan> type() { return TYPE; }
    }
    static void register(PayloadRegistrar registrar) {
        registrar.versioned("4.0-stress-scan-v1").optional().playToClient(Scan.TYPE,Scan.CODEC,
                (scan,ctx)->ctx.enqueueWork(()->com.ruskserver.moveearth_addtional.client.flight.StressOverlay.update(scan)));
    }

    static final class Sample {
        private final List<ServerPlayer> viewers=new ArrayList<>();
        private final Map<BlockPos,Integer> loads=new HashMap<>();

        static Sample begin(Frame frame) {
            if ((frame.level().getGameTime()+frame.renderGeneration())%4!=0) return null;
            var center=frame.transform().toWorld(frame.localCenterOfMass());
            Sample sample=null;
            for(var player:frame.level().players()) {
                if (!worn(player) || player.distanceToSqr(center)>96*96 || !player.connection.hasChannel(Scan.TYPE)) continue;
                if (sample==null) sample=new Sample();
                sample.viewers.add(player);
            }
            return sample;
        }

        void record(FlightStructuralCut cut) {
            if(cut.weakest()!=null) record(cut.weakest().pos(),cut.load());
        }

        void record(BlockPos pos,double ratio) {
            if (ratio>=.5) loads.merge(pos,(int)Math.min(255,Math.floor(ratio*100)),Math::max);
        }

        List<Hotspot> points() {
            return loads.entrySet().stream().sorted(Map.Entry.<BlockPos,Integer>comparingByValue().reversed()
                    .thenComparing(Map.Entry::getKey)).limit(48).map(e->new Hotspot(e.getKey(),e.getValue())).toList();
        }

        void send(Frame frame) {
            if (loads.isEmpty()) return;
            var packet=new Scan(frame.level().dimension().location(),frame.backingOrigin(),frame.renderGeneration(),points());
            for(var viewer:viewers) PacketDistributor.sendToPlayer(viewer,packet);
        }
    }
}
