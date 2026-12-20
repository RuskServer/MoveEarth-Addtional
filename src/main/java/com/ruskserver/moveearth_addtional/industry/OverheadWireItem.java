package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoutingPackets.*;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.network.PacketDistributor;

public final class OverheadWireItem extends Item {
    private record Anchor(WeakReference<OverheadNode> node,long expires) {}
    private final Map<ServerPlayer,Anchor> starts=new WeakHashMap<>();
    OverheadWireItem() { super(new Properties()); }

    static boolean allowed(ServerPlayer p,BlockPos pos) {
        var level=p.serverLevel();
        return level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(p,pos) && MachineAccess.permitted(p,pos);
    }
    private void select(ServerPlayer p,OverheadNode node) {
        if (node==null) starts.remove(p);
        else starts.put(p,new Anchor(new WeakReference<>(node),p.tickCount+2400));
        if (p.connection.hasChannel(WireSelection.TYPE))
            PacketDistributor.sendToPlayer(p,new WireSelection(new Selection(p.level().dimension().location(),
                    node==null?null:node.getBlockPos(),WireSpan.LIMIT.get())));
    }
    private InteractionResult fail(ServerPlayer p,String key,Object... args) {
        p.displayClientMessage(MoveEarthMessage.warning(Component.translatable("wire.moveearth_addtional."+key,args)),true);
        return InteractionResult.FAIL;
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        var level=ctx.getLevel();
        var b=OverheadNode.at(level,ctx.getClickedPos());
        if (b==null) return InteractionResult.PASS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        var to=b.getBlockPos();
        if (!p.getAbilities().mayBuild || !allowed(p,to)) return fail(p,"denied");
        var saved=starts.get(p);
        var a=saved==null || p.tickCount>saved.expires ? null : saved.node.get();
        b.prune();
        if (a==null || a.isRemoved() || a.getLevel()!=level || OverheadNode.at(level,a.getBlockPos())!=a) {
            select(p,b);
            return InteractionResult.CONSUME;
        }
        var from=a.getBlockPos();
        if (a==b) {
            select(p,null);
            return InteractionResult.CONSUME;
        }
        if (!allowed(p,from)) return fail(p,"denied");
        a.prune();
        var existing=a.link(to);
        if (existing!=null) {
            if (!p.isSecondaryUseActive()) return fail(p,"unlink");
            a.disconnect(existing);
        } else {
            int x=a.socket(to), y=b.socket(from);
            if (x<0 || y<0) return fail(p,"full");
            int cost=new WireSpan(a.contact(x),b.contact(y)).cost();
            int max=WireSpan.LIMIT.get();
            if (cost>max) return fail(p,"long",cost,max);
            if (com.ruskserver.lunar.api.LunarShips.shipAtBacking(p.serverLevel(),from).isPresent() || com.ruskserver.lunar.api.LunarShips.shipAtBacking(p.serverLevel(),to).isPresent()) return fail(p,"fixed");
            var network=ConduitNetwork.of(p.serverLevel());
            var owner=network.ownerAt(from);
            if (!OverheadNode.crosses(from,to,q->allowed(p,q) && owner.equals(network.ownerAt(q)))) return fail(p,"denied");
            if (!p.isCreative() && ctx.getItemInHand().getCount()<cost) return fail(p,"short",cost);
            a.connect(b,x,y,p.isCreative()?0:cost);
            if (!p.isCreative()) ctx.getItemInHand().shrink(cost);
        }
        select(p,null);
        return InteractionResult.CONSUME;
    }
}
