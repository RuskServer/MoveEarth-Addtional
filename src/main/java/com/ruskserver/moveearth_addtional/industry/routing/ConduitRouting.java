package com.ruskserver.moveearth_addtional.industry.routing;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorBlock;
import com.ruskserver.moveearth_addtional.industry.SteamPipeBlock;
import com.ruskserver.moveearth_addtional.industry.UtilityLines;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorRoutes;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorRoutes.Endpoint;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ConduitRouting {
    private static final int SELECTION_LIFETIME = 20 * 120;
    private static final Map<ServerPlayer, Anchor> ANCHORS = new WeakHashMap<>();

    private ConduitRouting() {}

    static void click(ServerPlayer player, ConduitRoutingPackets.Click click) {
        ServerLevel world = player.serverLevel();
        var held = player.getMainHandItem();
        if (!(held.getItem() instanceof RoutedConduitItem conduit) || !player.getAbilities().mayBuild
                || !player.isAlive() || player.isSpectator() || player.isSecondaryUseActive()
                || player.getCooldowns().isOnCooldown(held.getItem())) return;
        if (!player.connection.hasChannel(ConduitRoutingPackets.Selection.TYPE)) return;
        boolean conveyor = conduit.getBlock() instanceof ConveyorBlock;
        if (conveyor && !player.connection.hasChannel(ConduitRoutingPackets.ConveyorSelection.TYPE)) return;
        BlockHitResult hit = validatedHit(player, click.hit());
        if (hit == null) {
            warn(player, "endpoint");
            return;
        }

        try (var origin = ActionContext.push(player)) {
            var interaction = CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit);
            if (interaction.isCanceled() || interaction.getUseItem().isFalse()) return;
            BlockPos end = ConduitRoute.endpoint(player, conduit, hit);
            if (end == null || !ConduitRoute.available(world, end)) {
                warn(player, "endpoint");
                return;
            }
            var face = ConduitRoute.routeFace(player, conduit, hit);
            var endpoint = conveyor ? new Endpoint(hit.getBlockPos(), face) : null;
            Anchor anchor = ANCHORS.get(player);
            if (anchor == null || !valid(player, anchor)) {
                if (!ConduitRoute.startable(world, conduit, end) || !world.mayInteract(player, end)) {
                    warn(player, "endpoint");
                    return;
                }
                int slot = player.getInventory().selected;
                if (endpoint != null && !ConveyorRoutes.canSelect(player, endpoint)) {
                    warn(player, "conveyor_endpoint");
                    return;
                }
                var selected = new Anchor(world, end.immutable(), conduit, slot, world.getGameTime() + SELECTION_LIFETIME, endpoint);
                ANCHORS.put(player, selected);
                sendSelection(player, selected);
                return;
            }
            if (end.equals(anchor.pos()) && java.util.Objects.equals(endpoint, anchor.endpoint())) {
                clear(player);
                return;
            }

            var plan = ConduitRoute.plan(player, conduit, anchor.pos(), end,
                    anchor.endpoint() == null ? null : anchor.endpoint().face(), face);
            if (plan.status() == ConduitRoute.Status.TOO_LONG) {
                warn(player, "too_long", ConduitRoute.MAX_POSITIONS);
                return;
            }
            if (plan.status() != ConduitRoute.Status.READY) {
                warn(player, "blocked");
                return;
            }
            if (endpoint != null && !ConveyorRoutes.canConnect(player, anchor.endpoint(), endpoint, plan)) {
                warn(player, "conveyor_endpoint");
                return;
            }
            if (plan.signature(conduit) != click.signature()) {
                sendSelection(player, anchor);
                warn(player, "changed");
                return;
            }
            int count = plan.materialCost(world);
            if (plan.placements().isEmpty()) {
                if (endpoint != null) {
                    ConveyorRoutes.install(world, anchor.endpoint(), endpoint, plan);
                    player.displayClientMessage(MoveEarthMessage.success(text("conveyor_placed")), true);
                }
                clear(player);
                return;
            }
            if (!player.getAbilities().instabuild && held.getCount() < count) {
                warn(player, "materials", conduit.getDescription(), count);
                return;
            }
            for (var piece : plan.placements()) {
                if (!world.mayInteract(player, piece.pos())) {
                    warn(player, "denied");
                    return;
                }
            }

            // ItemStack.useOn supplies the normal NeoForge snapshots, multi-place event and cancellation rollback.
            if (world.captureBlockSnapshots || !held.useOn(new RoutePlacement(player, hit, plan)).consumesAction()) {
                warn(player, "denied");
                return;
            }
            if (endpoint != null) ConveyorRoutes.install(world, anchor.endpoint(), endpoint, plan);
            var last = plan.placements().getLast();
            var sound = last.state().getSoundType(world, last.pos(), player);
            world.playSound(null, last.pos(), sound.getPlaceSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
            world.gameEvent(GameEvent.BLOCK_PLACE, last.pos(), GameEvent.Context.of(player, last.state()));
            player.swing(InteractionHand.MAIN_HAND, true);
            player.resetLastActionTime();
            player.getCooldowns().addCooldown(held.getItem(), 4);
            player.displayClientMessage(MoveEarthMessage.success(endpoint == null
                    ? text("placed", conduit.getDescription(), count) : text("conveyor_placed")), true);
            clear(player);
        }
    }

    private static BlockHitResult validatedHit(ServerPlayer player, BlockHitResult claimed) {
        ServerLevel world = player.serverLevel();
        BlockPos clicked = claimed.getBlockPos();
        if (claimed.getType() != HitResult.Type.BLOCK || !ConduitRoute.available(world, clicked)
                || !world.mayInteract(player, clicked) || !player.canInteractWithBlock(clicked, 0.5)) return null;

        Vec3 eye = player.getEyePosition();
        Vec3 target = claimed.getLocation();
        Vec3 center = Vec3.atCenterOf(clicked);
        if (!(target.distanceToSqr(center) <= 0.751)
                || !(target.distanceToSqr(eye) <= Math.pow(player.blockInteractionRange() + 0.5, 2))) return null;
        // A placement packet can only refer to a visible block face along this bounded ray.
        Vec3 beyond = target.add(target.subtract(eye).normalize().scale(0.02));
        var actual = world.clip(new ClipContext(eye, beyond, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return actual.getType() == HitResult.Type.BLOCK && actual.getBlockPos().equals(clicked)
                && actual.getDirection() == claimed.getDirection() ? actual : null;
    }

    static void clear(ServerPlayer player) {
        if (ANCHORS.remove(player) != null) sendSelection(player, null, player.getInventory().selected);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Anchor anchor = ANCHORS.get(player);
        if (anchor != null && !valid(player, anchor)) clear(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ANCHORS.remove(player);
    }

    private static boolean valid(ServerPlayer player, Anchor anchor) {
        return player.serverLevel() == anchor.level() && player.getInventory().selected == anchor.slot()
                && player.getMainHandItem().is(anchor.item()) && player.isAlive()
                && !player.isSpectator() && anchor.level().getGameTime() <= anchor.expires();
    }

    private static void sendSelection(ServerPlayer player, Anchor anchor) {
        var selected = new ConduitRoutingPackets.Selection(player.level().dimension().location(), anchor.pos(), anchor.slot());
        if (anchor.endpoint() == null) PacketDistributor.sendToPlayer(player, selected);
        else PacketDistributor.sendToPlayer(player, new ConduitRoutingPackets.ConveyorSelection(selected, anchor.endpoint().face()));
    }

    private static void sendSelection(ServerPlayer player, BlockPos pos, int slot) {
        if (player.connection.hasChannel(ConduitRoutingPackets.Selection.TYPE)) {
            PacketDistributor.sendToPlayer(player, new ConduitRoutingPackets.Selection(
                    player.level().dimension().location(), pos, slot));
        }
    }

    private static void warn(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(MoveEarthMessage.warning(text(key, args)), true);
    }

    public static Component text(String key, Object... args) {
        return Component.translatable("message.moveearth_addtional.conduit_route." + key, args);
    }

    private record Anchor(ServerLevel level, BlockPos pos, RoutedConduitItem item, int slot, long expires, Endpoint endpoint) {}

    static final class RoutePlacement extends UseOnContext {
        private final ServerLevel world;
        private final ConduitRoute.Plan plan;

        RoutePlacement(ServerPlayer player, BlockHitResult hit, ConduitRoute.Plan plan) {
            super(player, InteractionHand.MAIN_HAND, hit);
            world = player.serverLevel();
            this.plan = plan;
        }

        InteractionResult place() {
            int snapshotsBefore = world.capturedBlockSnapshots.size();
            int cost = plan.materialCost(world);
            for (var piece : plan.placements()) {
                var old = world.getBlockState(piece.pos());
                boolean reusable = old.getBlock() instanceof ConveyorBlock && old.is(piece.state().getBlock())
                        && !old.getValue(ConveyorBlock.LINKED);
                if (getItemInHand().getItem() instanceof RoutedConduitItem held && held.getBlock() instanceof SteamPipeBlock) {
                    int before=SteamPipeBlock.mask(old), after=SteamPipeBlock.mask(piece.state());
                    reusable=UtilityLines.addsOne(before,after) && (before^after)==SteamPipeBlock.mask(held.getBlock().defaultBlockState());
                }
                if ((!old.isAir() && !reusable) || !world.setBlock(piece.pos(), piece.state(), Block.UPDATE_ALL)) {
                    rollback(snapshotsBefore);
                    return InteractionResult.FAIL;
                }
            }
            getItemInHand().consume(cost, getPlayer());
            return InteractionResult.CONSUME;
        }

        private void rollback(int firstSnapshot) {
            boolean capturing = world.captureBlockSnapshots;
            boolean restoring = world.restoringBlockSnapshots;
            world.captureBlockSnapshots = false;
            world.restoringBlockSnapshots = true;
            var snapshots = world.capturedBlockSnapshots;
            try (var ignored = ActionContext.push(null)) {
                for (int index = snapshots.size() - 1; index >= firstSnapshot; index--) {
                    snapshots.get(index).restore(Block.UPDATE_CLIENTS);
                }
            } finally {
                snapshots.subList(firstSnapshot, snapshots.size()).clear();
                world.restoringBlockSnapshots = restoring;
                world.captureBlockSnapshots = capturing;
            }
        }
    }
}
