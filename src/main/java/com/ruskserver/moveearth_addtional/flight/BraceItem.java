package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.industry.MachineAccess;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import java.util.*;
import com.ruskserver.moveearth_addtional.item.ModItems;

public final class BraceItem extends Item {
    public final boolean steel;
    record Start(Brace.End end, String block, UUID ship, boolean steel, InteractionHand hand, int slot, ItemStack held, long expires, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level) {}
    static final Map<ServerPlayer,Start> starts = new WeakHashMap<>();

    public BraceItem(boolean steel) { super(new Properties()); this.steel = steel; }

    public static Brace.End anchor(BlockPos p, Direction face, Vec3 point) {
        return new Brace.End(p.immutable(),face,point.subtract(Vec3.atLowerCornerOf(p)));
    }
    private static boolean allowed(ServerPlayer p, BlockPos pos, UUID ship) {
        var w=p.serverLevel();
        if (!w.hasChunkAt(pos) || !Objects.equals(ship,LunarShips.shipAtBacking(w,pos).orElse(null))) return false;
        var state=w.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(w,pos)<0 || state.getShape(w,pos).isEmpty()) return false;
        if (ship!=null) return FlightControl.allowed(p,pos);
        return w.getWorldBorder().isWithinBounds(pos) && w.mayInteract(p,pos) && MachineAccess.permitted(p,pos);
    }
    private InteractionResult fail(ServerPlayer p,String id) {
        p.displayClientMessage(MoveEarthMessage.warning(Component.translatable("brace.moveearth_addtional."+id,steel?12:6)),true);
        return InteractionResult.FAIL;
    }
    static Start current(ServerPlayer p){
        var start=starts.get(p);
        if(start!=null && (!p.isAlive() || p.isSpectator() || start.expires()<p.serverLevel().getGameTime()
                || !start.level().equals(p.serverLevel().dimension()) || start.slot()!=p.getInventory().selected
                || start.held().isEmpty() || start.held()!=p.getItemInHand(start.hand()))){
            starts.remove(p);
            return null;
        }
        return start;
    }

    private static InteractionResult detach(ServerPlayer p, BraceData.Link link, BlockPos pos){
        var w=p.serverLevel();
        var b=link.brace();
        if(!p.mayBuild() || p.isSpectator() || ShipyardService.inDesign(p) || !BraceData.valid(w,link)
                || !allowed(p,b.a().pos(),link.ship()) || !allowed(p,b.b().pos(),link.ship())){
            p.displayClientMessage(MoveEarthMessage.warning(Component.translatable("brace.moveearth_addtional.denied")),true);
            return InteractionResult.FAIL;
        }
        if (!BraceData.get(w).branches(link).isEmpty()) {
            p.displayClientMessage(MoveEarthMessage.warning(Component.translatable("brace.moveearth_addtional.supporting")),true);
            return InteractionResult.FAIL;
        }
        BraceData.get(w).remove(link);
        if(link.paid() && !p.isCreative()){
            var refund=new ItemStack(b.steel()?ModItems.STEEL_BRACE.get():ModItems.WOODEN_BRACE.get());
            if(!p.addItem(refund))p.drop(refund,false);
        }
        starts.remove(p);
        BraceSync.refresh(p);
        var at=VehicleSpace.worldPosition(w,pos.getCenter());
        w.playSound(null,at.x,at.y,at.z,b.steel()?SoundEvents.METAL_BREAK:SoundEvents.WOOD_BREAK,SoundSource.BLOCKS,.45f,1);
        p.displayClientMessage(MoveEarthMessage.success(Component.translatable("brace.moveearth_addtional.removed")),true);
        return InteractionResult.CONSUME;
    }

    public static InteractionResult wrench(UseOnContext ctx){
        if(!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isShiftKeyDown())return InteractionResult.PASS;
        var end=anchor(ctx.getClickedPos(),ctx.getClickedFace(),ctx.getClickLocation());
        var link=BraceData.get(p.serverLevel()).nearest(end,null);
        return link==null?InteractionResult.PASS:detach(p,link,end.pos());
    }

    static void join(ServerPlayer p, BraceSync.Join target) {
        var start=current(p);
        if (start==null || start.hand()!=InteractionHand.MAIN_HAND || !(start.held.getItem() instanceof BraceItem item)) return;
        var w=p.serverLevel();
        var data=BraceData.get(w);
        var parent=data.at(target.first()).stream().filter(l -> !l.brace().branch()
                && l.brace().a().pos().equals(target.first()) && l.brace().b().pos().equals(target.last())
                && Objects.equals(l.ship(),start.ship)).findFirst().orElse(null);
        var foot=start.end.pos();
        if (parent==null || !p.mayBuild() || ShipyardService.inDesign(p) || !allowed(p,foot,start.ship)
                || !start.block.equals(BraceData.block(w,foot)) || !BraceData.valid(w,parent)
                || !allowed(p,target.first(),start.ship) || !allowed(p,target.last(),start.ship)) {
            item.fail(p,"denied"); return;
        }
        var branch=parent.brace().join(start.end,item.steel,target.step());
        if (!branch.fits()) { item.fail(p,"span"); return; }
        var hit=start.ship==null?branch.visualTip():LunarShips.projectBacking(w,branch.visualTip()).orElse(null);
        if (hit==null || !visible(p,hit)) { item.fail(p,"denied"); return; }
        for (var existing : data.branches(parent)) {
            if (existing.brace().a().pos().equals(foot)
                    || existing.brace().visualTip().distanceToSqr(branch.visualTip())<.32*.32) {
                item.fail(p,"occupied"); return;
            }
        }
        if (branch.feet().stream().anyMatch(e -> data.at(e.pos()).size()>=6)) { item.fail(p,"full"); return; }
        data.add(new BraceData.Link(branch,start.ship,start.block,parent.first(),!p.isCreative()));
        if (!p.isCreative()) start.held.shrink(1);
        starts.remove(p);
        BraceSync.refresh(p);
        w.playSound(null,hit.x,hit.y,hit.z,SoundEvents.ANVIL_PLACE,SoundSource.BLOCKS,.45f,1.2f);
        p.displayClientMessage(MoveEarthMessage.success(Component.translatable("brace.moveearth_addtional.joined")),true);
    }

    private static boolean visible(ServerPlayer player, Vec3 point) {
        var eye=player.getEyePosition();
        var delta=point.subtract(eye);
        var aim=player.getLookAngle();
        double depth=delta.dot(aim);
        if (depth<=0 || delta.length()>player.blockInteractionRange()+.35
                || delta.subtract(aim.scale(depth)).lengthSqr()>.55*.55) return false;
        var level=player.serverLevel();
        var stop=point.subtract(delta.normalize().scale(Math.min(.09,delta.length()*.5)));
        var hit=level.clip(new net.minecraft.world.level.ClipContext(eye,stop,
                net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,player));
        return hit.getType()==HitResult.Type.MISS && LunarShips.clipHulls(level,eye,stop,Set.of()).isEmpty();
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx){
        return useOn(ctx);
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        var w=p.serverLevel();
        var pos=ctx.getClickedPos();
        var ship=LunarShips.shipAtBacking(w,pos).orElse(null);
        if (!p.mayBuild() || ShipyardService.inDesign(p) || !allowed(p,pos,ship)) return fail(p,"denied");
        var end=anchor(pos,ctx.getClickedFace(),ctx.getClickLocation());
        if (!(end.offset().distanceToSqr(.5,.5,.5)<=3)) return fail(p,"denied");
        var data=BraceData.get(w);
        var start=current(p);
        if (start==null || start.hand()!=ctx.getHand() || start.steel!=steel) {
            if(p.isShiftKeyDown()){
                var link=data.nearest(end,steel);
                if(link!=null)return detach(p,link,pos);
            }
            starts.put(p,new Start(end,BraceData.block(w,pos),ship,steel,ctx.getHand(),p.getInventory().selected,p.getItemInHand(ctx.getHand()),w.getGameTime()+2400,w.dimension()));
            p.displayClientMessage(MoveEarthMessage.info(Component.translatable("brace.moveearth_addtional.first",steel?12:6)),true);
            BraceSync.refresh(p);
            return InteractionResult.CONSUME;
        }
        var a=start.end.pos();
        if (!Objects.equals(ship,start.ship) || !allowed(p,a,ship) || !start.block.equals(BraceData.block(w,a))) {
            starts.remove(p);
            BraceSync.refresh(p);
            return fail(p,"denied");
        }
        if (!a.equals(pos)) {

            var old=data.at(a).stream().filter(l -> !l.brace().branch() && l.brace().peer(a).equals(pos)).findFirst().orElse(null);
            if (old!=null) {
                if (!p.isShiftKeyDown() || old.brace().steel()!=steel) return fail(p,"exists");
                return detach(p,old,pos);
            } else {
                var brace=new Brace(start.end,end,steel);
                if (!brace.fits()) return fail(p,"span");
                if (data.at(a).size()>=6 || data.at(pos).size()>=6) return fail(p,"full");
                data.add(new BraceData.Link(brace,ship,start.block,BraceData.block(w,pos),!p.isCreative()));
                if (!p.isCreative()) ctx.getItemInHand().shrink(1);
            }
            var at=VehicleSpace.worldPosition(w,end.point());
            w.playSound(null,at.x,at.y,at.z,steel?SoundEvents.ANVIL_PLACE:SoundEvents.WOOD_PLACE,SoundSource.BLOCKS,.45f,1.2f);
        }
        starts.remove(p);
        BraceSync.refresh(p);
        return InteractionResult.CONSUME;
    }
}
