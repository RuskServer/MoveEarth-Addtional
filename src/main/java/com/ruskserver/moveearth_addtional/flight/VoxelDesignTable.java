package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class VoxelDesignTable extends DesignTableBlock {
    public VoxelDesignTable(Properties properties){super(properties);}
    private static final int CREATIVE_TIER = 3;

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return context.getPlayer() != null && context.getPlayer().isCreative()
                ? super.getStateForPlacement(context) : null;
    }

    public record Edit(ResourceLocation dimension,BlockPos table,VoxelStyle style,int tier) implements CustomPacketPayload {
        static final Type<Edit> OPEN=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"voxel_studio"));
        static final StreamCodec<FriendlyByteBuf,Edit> CODEC=StreamCodec.of((buf,p)->{
            buf.writeResourceLocation(p.dimension);buf.writeBlockPos(p.table);
            buf.writeByte(p.tier);
            for(int value:p.style.pack())buf.writeInt(value);
        },buf->{
            var dim=buf.readResourceLocation();var pos=buf.readBlockPos();
            int tier=buf.readUnsignedByte();
            int[] raw=new int[VoxelStyle.WORDS];
            for(int i=0;i<raw.length;i++)raw[i]=buf.readInt();
            return new Edit(dim,pos,VoxelStyle.decode(raw),tier);
        });
        @Override public Type<Edit> type(){return OPEN;}
    }
    static void register(PayloadRegistrar registrar){
        registrar.versioned("voxel-studio-v4").optional().playBidirectional(Edit.OPEN,Edit.CODEC,(p,c)->c.enqueueWork(()->{
            if(p.style==null)return;
            if(c.player() instanceof ServerPlayer player)export(player,p);
            else com.ruskserver.moveearth_addtional.client.flight.VoxelStudio.open(p);
        }));
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if (!player.isCreative()) {
            if (player instanceof ServerPlayer sp)
                sp.displayClientMessage(MoveEarthMessage.warning(Component.translatable("voxel.moveearth_addtional.creative_only")), true);
            return InteractionResult.FAIL;
        }
        var dim=level.dimension().location();
        if(player instanceof ServerPlayer sp&&canUse(sp,dim,pos,this)&&sp.connection.hasChannel(Edit.OPEN)){
            var stack=sp.getMainHandItem();
            if(!stack.is(ModItems.VOXEL_PROP.get()))stack=sp.getOffhandItem();
            PacketDistributor.sendToPlayer(sp,new Edit(dim,pos.immutable(),stack.is(ModItems.VOXEL_PROP.get())?VoxelStyle.read(stack):VoxelStyle.ALDER,CREATIVE_TIER));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    private static void export(ServerPlayer player,Edit p){
        if(!player.isCreative() || !canUse(player,p.dimension,p.table,ModBlocks.VOXEL_DESIGN_TABLE.get()))return;
        if(!p.style.exportable(CREATIVE_TIER)){
            if(p.style.action()!=0){
                player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("voxel.moveearth_addtional.preview_only")));
                return;
            }
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("voxel.moveearth_addtional.locked",
                    VoxelStyle.era(p.style.required()))));
            return;
        }
        var item=ModItems.VOXEL_PROP.get();
        if(player.getCooldowns().isOnCooldown(item))return;
        var inventory=player.getInventory();
        int slot=inventory.getFreeSlot();
        if(slot<0){
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("voxel.moveearth_addtional.full")));
            return;
        }
        var stack=item.getDefaultInstance();p.style.write(stack);
        inventory.setItem(slot,stack);inventory.setChanged();
        player.getCooldowns().addCooldown(item,10);
        player.sendSystemMessage(MoveEarthMessage.success(Component.translatable("voxel.moveearth_addtional.done")));
    }
}
