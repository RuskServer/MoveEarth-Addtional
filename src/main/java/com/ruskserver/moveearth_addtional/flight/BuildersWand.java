package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.*;
import com.ruskserver.moveearth_addtional.block.*;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryPlacementAccess;
import com.ruskserver.moveearth_addtional.shipyard.BlockContacts;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid="moveearth_addtional")
public final class BuildersWand extends Item {
    private static final int LIMIT=64;
    private record Request(ServerLevel level,InteractionHand hand,BlockPos source,Direction face,Block block,UUID ship) {}
    private static final Map<ServerPlayer,Request> PENDING=new WeakHashMap<>();

    public BuildersWand() { super(new Properties().stacksTo(1)); }

    static List<BlockPos> plane(BlockPos root,Direction face,Predicate<BlockPos> matches) {
        var queue=new ArrayDeque<BlockPos>();
        var seen=new HashSet<BlockPos>();
        var result=new ArrayList<BlockPos>();
        var offsets=BlockContacts.inPlane(face);
        queue.add(root);
        seen.add(root);
        while (!queue.isEmpty() && result.size()<LIMIT) {
            var cell=queue.remove();
            if (!matches.test(cell)) continue;
            result.add(cell);
            for (var offset:offsets) {
                var next=cell.offset(offset);
                if (seen.add(next)) queue.add(next);
            }
        }
        return result;
    }

    private static boolean structural(BlockState state) {
        var b=state.getBlock();
        if (state.hasBlockEntity() || !(b.asItem() instanceof BlockItem item) || item.getBlock()!=b
                || b instanceof GameMasterBlock || b instanceof LunarPlacementFootprint) return false;
        return b instanceof WingBlock || b instanceof ConnectedPanelBlock || b instanceof ArmorShapes.Vertical
                || b instanceof SlabBlock || b instanceof StairBlock || b instanceof RotatedPillarBlock
                || b instanceof WallBlock || b instanceof FenceBlock || b instanceof IronBarsBlock
                || b instanceof TransparentBlock
                || b.getClass()==Block.class || b instanceof ColoredFallingBlock || b instanceof WoolCarpetBlock;
    }

    private static BlockState copy(BlockState source,ServerLevel level,BlockPos target) {
        var b=source.getBlock();
        BlockState next=b instanceof WingBlock || b instanceof ArmorShapes.Vertical ? source : b.defaultBlockState();
        next=transfer(next,source,BlockStateProperties.HORIZONTAL_FACING);
        next=transfer(next,source,BlockStateProperties.AXIS);
        next=transfer(next,source,BlockStateProperties.SLAB_TYPE);
        next=transfer(next,source,BlockStateProperties.HALF);
        next=transfer(next,source,ArmorShapes.PAINT);
        return Block.updateFromNeighbourShapes(next,level,target);
    }

    private static <T extends Comparable<T>> BlockState transfer(BlockState next,BlockState source,Property<T> key) {
        return next.hasProperty(key) ? next.setValue(key,source.getValue(key)) : next;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context instanceof Batch batch) return batch.place();
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var level=player.serverLevel();
        var pos=context.getClickedPos().immutable();
        var state=level.getBlockState(pos);
        if (!structural(state)) return warn(player,"unsupported");
        if (!player.getCooldowns().isOnCooldown(this))
            PENDING.putIfAbsent(player,new Request(level,context.getHand(),pos,context.getClickedFace(),
                    state.getBlock(),LunarShips.shipAtBacking(level,pos).orElse(null)));
        return InteractionResult.CONSUME;
    }

    // Leave the original right-click snapshot scope before starting a cancellable multi-placement.
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var request=PENDING.remove(player);
        if (request==null) return;
        var tool=player.getItemInHand(request.hand);
        var level=player.serverLevel();
        if (level!=request.level || !(tool.getItem() instanceof BuildersWand) || !player.isAlive()
                || player.isSpectator() || !player.mayBuild() || player.getCooldowns().isOnCooldown(tool.getItem())
                || !level.hasChunkAt(request.source) || level.captureBlockSnapshots || AirTdm.arena(level)
                || ShipyardService.inDesign(player)) return;
        if (request.ship!=null && !FlightControl.allowed(player,request.source)) {
            warn(player,"blocked");
            return;
        }
        try(var scope=ActionContext.push(player)) {
            extend(player,request,tool);
        }
    }

    private static boolean accessible(ServerPlayer player,Request r,BlockPos pos) {
        var level=r.level;
        if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)
                || !Objects.equals(r.ship,LunarShips.shipAtBacking(level,pos).orElse(null))) return false;
        if (r.ship==null && LunarShips.isBackingChunk(level,pos.getX()>>4,pos.getZ()>>4)) return false;
        var visible=VehicleSpace.worldPos(level,pos);
        return level.getWorldBorder().isWithinBounds(visible) && level.mayInteract(player,visible)
                && !level.isOutsideBuildHeight(visible);
    }

    static Plan preview(ServerPlayer player, WandPreview.Aim aim) {
        var level=player.serverLevel();
        var source=aim.source();
        if (!level.hasChunkAt(source) || level.isOutsideBuildHeight(source)
                || player.isSpectator() || AirTdm.arena(level) || ShipyardService.inDesign(player)) return null;
        var center=VehicleSpace.worldPosition(level,source.getCenter());
        double reach=player.blockInteractionRange()+1.5;
        if (player.getEyePosition().distanceToSqr(center)>reach*reach) return null;
        var state=level.getBlockState(source);
        if (!structural(state)) return null;
        var ship=LunarShips.shipAtBacking(level,source).orElse(null);
        var request=new Request(level,aim.hand(),source,aim.face(),state.getBlock(),ship);
        var plan=plan(player,request);
        if (!player.mayBuild() || ship!=null && !FlightControl.allowed(player,source)) plan.denied=true;
        return plan;
    }

    static final class Plan {
        final Map<BlockPos,BlockState> pieces=new LinkedHashMap<>();
        final Map<BlockPos,BlockState> candidates=new LinkedHashMap<>();
        final List<ItemStack> materials=new ArrayList<>();
        int cost, required, available;
        boolean denied;
    }

    private static Plan plan(ServerPlayer player,Request r) {
        var plan=new Plan();
        var level=r.level;
        var item=r.block.asItem();

        int available=player.isCreative()?Integer.MAX_VALUE:0;
        if (!player.isCreative()) {
            var plain=item.getDefaultInstance();
            for (var stack:player.getInventory().items) {
                if (!ItemStack.isSameItemSameComponents(stack,plain)) continue;
                plan.materials.add(stack);
                available+=stack.getCount();
            }
        }
        plan.available=available;
        for (var pos:plane(r.source,r.face,p->accessible(player,r,p) && level.getBlockState(p).is(r.block)
                && accessible(player,r,p.relative(r.face)) && level.getBlockState(p.relative(r.face)).isAir())) {
            var dst=pos.relative(r.face);
            var source=level.getBlockState(pos);
            var next=copy(source,level,dst);
            plan.candidates.put(dst,next.is(r.block)?next:source);
            if (!next.is(r.block) || !next.canSurvive(level,dst)) continue;
            if (r.ship!=null ? !LunarShips.canExtend(level,r.ship,dst,next)
                    : !level.isUnobstructed(next,dst,net.minecraft.world.phys.shapes.CollisionContext.empty())) continue;
            int amount=next.hasProperty(BlockStateProperties.SLAB_TYPE)
                    && next.getValue(BlockStateProperties.SLAB_TYPE)==SlabType.DOUBLE?2:1;
            plan.required+=amount;
            if (plan.required>available) continue;
            if (!TerritoryPlacementAccess.permits(player,level,VehicleSpace.worldPos(level,dst))) plan.denied=true;
            plan.pieces.put(dst,next);
            plan.cost+=amount;
        }
        return plan;
    }

    private static void extend(ServerPlayer player,Request r,ItemStack tool) {
        var level=r.level;
        var plan=plan(player,r);
        if (plan.available==0) { warn(player,"materials"); return; }
        if (plan.denied) { warn(player,"blocked"); return; }
        var pieces=plan.pieces;
        var materials=plan.materials;
        int cost=plan.cost;
        if (pieces.isEmpty()) { warn(player,"blocked"); return; }
        var batch=new Batch(player,r,pieces);
        if (!tool.useOn(batch).consumesAction()) { warn(player,"blocked"); return; }
        for (var stack:materials) {
            int used=Math.min(stack.getCount(),cost);
            stack.shrink(used);
            cost-=used;
            if (cost==0) break;
        }
        if (r.ship!=null) for(var pos:pieces.keySet())
            NeoForge.EVENT_BUS.post(new LunarBlockPlacedEvent(player,level,pos));
        var sound=r.block.defaultBlockState().getSoundType();
        level.playSound(null,VehicleSpace.worldPos(level,r.source),sound.getPlaceSound(),SoundSource.BLOCKS,1,.9f);
        player.getCooldowns().addCooldown(tool.getItem(),5);
        player.displayClientMessage(MoveEarthMessage.success(Component.translatable(
                "wand.moveearth_addtional.placed",pieces.size())),true);
    }

    private static InteractionResult warn(ServerPlayer player,String key) {
        player.displayClientMessage(MoveEarthMessage.warning(Component.translatable("wand.moveearth_addtional."+key)),true);
        return InteractionResult.FAIL;
    }

    private static final class Batch extends UseOnContext {
        final Map<BlockPos,BlockState> pieces;
        final ServerLevel level;
        Batch(ServerPlayer player,Request r,Map<BlockPos,BlockState> pieces) {
            super(player,r.hand,new BlockHitResult(r.source.getCenter(),r.face,r.source,false));
            this.pieces=pieces;
            level=r.level;
        }
        InteractionResult place() {
            if (!level.captureBlockSnapshots || !level.capturedBlockSnapshots.isEmpty()) return InteractionResult.FAIL;
            for (var piece:pieces.entrySet()) {
                if (level.getBlockState(piece.getKey()).isAir()
                        && level.setBlock(piece.getKey(),piece.getValue(),Block.UPDATE_ALL)) continue;
                level.captureBlockSnapshots=false;
                level.restoringBlockSnapshots=true;
                try(var ignored=ActionContext.push(null)) {
                    for (var snapshot:level.capturedBlockSnapshots.reversed()) snapshot.restore(Block.UPDATE_CLIENTS);
                } finally {
                    level.capturedBlockSnapshots.clear();
                    level.restoringBlockSnapshots=false;
                    level.captureBlockSnapshots=true;
                }
                return InteractionResult.FAIL;
            }
            return InteractionResult.CONSUME;
        }
    }
}
