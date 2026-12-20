package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.fluids.FluidUtil;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class BastionEvents {
    private BastionEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;

        boolean restricted;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multiPlace) {
            restricted = multiPlace.getReplacedBlockSnapshots().stream()
                    .anyMatch(snapshot -> placementRestricted(player, level, snapshot.getPos(), snapshot.getState(), level.getBlockState(snapshot.getPos())));
        } else {
            restricted = placementRestricted(player, level, event.getPos(), event.getBlockSnapshot().getState(), event.getPlacedBlock());
        }
        if (!restricted) return;
        event.setCanceled(true);
        boolean treatyDenied=event instanceof BlockEvent.EntityMultiPlaceEvent multi
                ?multi.getReplacedBlockSnapshots().stream().anyMatch(snapshot->
                    com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.railEdit(player,level,snapshot.getPos(),snapshot.getState(),level.getBlockState(snapshot.getPos()))
                            ==com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.Decision.DENY)
                :com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.railEdit(player,level,event.getPos(),event.getBlockSnapshot().getState(),event.getPlacedBlock())
                        ==com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.Decision.DENY;
        if(treatyDenied)com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.deny(player);
        else BastionService.deny(player, BastionService.Action.BLOCK_PLACE);
    }

    private static boolean placementRestricted(net.minecraft.server.level.ServerPlayer player,
            net.minecraft.server.level.ServerLevel level,BlockPos pos,BlockState before,BlockState after){
        var decision=com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.railEdit(player,level,pos,before,after);
        if(decision==com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.Decision.DENY)return true;
        return decision!=com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.Decision.ALLOW
                &&BastionService.isRestricted(player,level,pos);
    }

    @SubscribeEvent
    public static void onUseItemOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !(player.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        ItemStack held = event.getItemStack();
        BastionService.Action action;
        BlockPos target;

        if (held.getItem() instanceof BucketItem) {
            var fluid = FluidUtil.getFluidContained(held).filter(contents -> !contents.isEmpty()).orElse(null);
            if (fluid == null) return;
            BlockPos clicked = event.getPos();
            BlockState state = level.getBlockState(clicked);
            target = state.getBlock() instanceof LiquidBlockContainer container
                    && container.canPlaceLiquid(player, level, clicked, state, fluid.getFluid())
                    ? clicked : clicked.relative(event.getFace());
            action = BastionService.Action.FLUID_PLACE;
        } else if (held.getItem() instanceof BoatItem || held.getItem() instanceof MinecartItem) {
            target = event.getPos();
            action = BastionService.Action.VEHICLE_PLACE;
        } else {
            return;
        }

        if (!BastionService.isRestricted(player, level, target)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        BastionService.deny(player, action);
    }

    @SubscribeEvent
    public static void onEnderPearl(EntityTeleportEvent.EnderPearl event) {
        var player = event.getPlayer();
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        BlockPos target = BlockPos.containing(event.getTarget());
        if (!BastionService.isRestricted(player, level, target)) return;
        event.setCanceled(true);
        BastionService.deny(player, BastionService.Action.ENDER_PEARL);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            // Migrate the old dismount ban without teleporting players who were on a transport at shutdown.
            BastionPlayerSavedData.get(player.server).clearReturn(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BastionService.clear();
    }
}
