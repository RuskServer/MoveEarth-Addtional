package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** One directional output per controller. No buffer, remote inventory or recursive routing. */
public final class DirectFeed {
    private int cell,mode;
    private boolean bonusFirst;
    private static final String KEY="WorkshopFeed";
    private static final String[] LABELS={"off","front","right","back","left","up","down"};

    static Direction face(Direction front,int mode){
        return switch(mode){
            case 1 -> front;
            case 2 -> front.getCounterClockWise();
            case 3 -> front.getOpposite();
            case 4 -> front.getClockWise();
            case 5 -> Direction.UP;
            case 6 -> Direction.DOWN;
            default -> null;
        };
    }

    void clear(){cell=mode=0;}
    void save(CompoundTag tag){if(mode!=0)tag.putInt(KEY,cell*8+mode);}
    void load(CompoundTag tag){
        int value=tag.getInt(KEY);
        clear();
        if(value>0 && value<27*8 && value%8<=6){cell=value/8;mode=value%8;}
    }

    private static SteamMachineEntity at(ServerLevel world,BlockPos pos){
        if(!world.hasChunkAt(pos))return null;
        var s=world.getBlockState(pos);
        if(ComplexAssembly.formed(s))return ComplexAssembly.controller(world,pos,s);
        return world.getBlockEntity(pos) instanceof SteamMachineEntity m?m:null;
    }

    public static InteractionResult configure(UseOnContext ctx){
        if(!ctx.isSecondaryUseActive() || ctx.getPlayer()==null)return InteractionResult.PASS;
        var p=ctx.getClickedPos();
        var s=ctx.getLevel().getBlockState(p);
        if(!(s.getBlock() instanceof SteamMachineBlock) && !ComplexAssembly.formed(s))return InteractionResult.PASS;
        if(!(ctx.getPlayer() instanceof ServerPlayer pl))return InteractionResult.SUCCESS;
        var w=pl.serverLevel();
        var m=at(w,p);
        if(m==null || !pl.mayBuild() || !m.canUse(pl) || !w.mayInteract(pl,p) || !w.mayInteract(pl,m.getBlockPos())
                || !MachineAccess.permitted(pl,p))return InteractionResult.FAIL;
        var feed=m.feed;
        int code=ComplexAssembly.member(s)?s.getValue(ComplexAssembly.PART):0;
        if(feed.cell!=code)feed.clear();
        feed.cell=code;
        var front=s.getValue(HORIZONTAL_FACING);
        do{
            feed.mode=(feed.mode+1)%LABELS.length;
        }while(feed.mode!=0 && at(w,p.relative(face(front,feed.mode)))==m);
        m.setChanged();
        pl.displayClientMessage(MoveEarthMessage.info(Component.translatable("industry.moveearth_addtional.feed."+LABELS[feed.mode])),true);
        return InteractionResult.CONSUME;
    }

    void tick(ServerLevel world,SteamMachineEntity source){
        if(mode==0 || Math.floorMod(world.getGameTime()+source.getBlockPos().asLong(),10)!=0)return;
        var inv=source.inventory();
        if(inv.getItem(3).isEmpty() && inv.getItem(5).isEmpty())return;
        var front=source.getBlockState().getValue(HORIZONTAL_FACING);
        var origin=source.getBlockPos();
        var outlet=ComplexAssembly.offset(origin,front,cell,1);
        if(at(world,outlet)!=source)return;
        var inlet=outlet.relative(face(front,mode));
        var target=at(world,inlet);
        if(target==null || target==source || target.isRemoved())return;
        var graph=ConduitNetwork.of(world);
        var owner=graph.ownerAt(origin);
        if(!owner.equals(graph.ownerAt(outlet)) || !owner.equals(graph.ownerAt(inlet))
                || !owner.equals(graph.ownerAt(target.getBlockPos())))return;
        if(owner.isEmpty() && !MachineTracking.samePlacer(source,target))return;
        for(int pass=0;pass<2;pass++){
            int slot=(pass==0)==bonusFirst?5:3;
            var stack=inv.getItem(slot);
            if(stack.isEmpty())continue;
            var handler=target.automation();
            int amount=Math.min(8,stack.getCount());
            for(int i=0;i<3;i++){
                if(!handler.isItemValid(i,stack))continue;
                var remainder=handler.insertItem(i,stack.copyWithCount(amount),false);
                int accepted=amount-remainder.getCount();
                if(accepted<=0)continue;
                inv.removeItem(slot,accepted);
                bonusFirst=slot==3;
                return;
            }
        }
    }
}
