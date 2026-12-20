package com.ruskserver.lunar.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.function.Function;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

public record ShipInteraction(ShipyardCircuit circuit, ServerLevel backing, ServerLevel outside, ServerPlayer player, Ship.Pose pose,
                              BlockHitResult localHit, Vec3 localLook) {
    private record Scope(ShipInteraction interaction, ServerPlayerGameMode mode,
                         Function<UseOnContext, InteractionResult> placement) {}

    private static final ThreadLocal<Scope> ACTIVE = new ThreadLocal<>();
    private static final ThreadLocal<BlockHitResult> ITEM_HIT = new ThreadLocal<>();

    BlockHitResult backingHit() {
        return new BlockHitResult(circuit.toBacking(localHit.getLocation()), localHit.getDirection(),
            circuit.toBacking(localHit.getBlockPos()), localHit.isInside());
    }

    public boolean validatedTarget(BlockPos pos) {
        return circuit.toBacking(localHit.getBlockPos()).equals(pos);
    }

    void run(ServerPlayerGameMode mode, Runnable action) {
        run(mode, action, null);
    }

    void use(Function<UseOnContext, InteractionResult> placement) {
        run(player.gameMode, () -> {
            for (InteractionHand hand : InteractionHand.values()) {
                var held = player.getItemInHand(hand);
                if (hand == InteractionHand.OFF_HAND && held.isEmpty()) break;
                var result = player.gameMode.useItemOn(player, backing, held, hand, backingHit());
                if (result != InteractionResult.PASS) break;
                if (ShipyardUse.usesItemRay(held)
                    && circuit.containsLocal(localHit.getBlockPos().relative(localHit.getDirection()))) {
                    ITEM_HIT.set(backingHit());
                    try {
                        if (player.gameMode.useItem(player, backing, held, hand) != InteractionResult.PASS) break;
                    } finally {
                        ITEM_HIT.remove();
                    }
                }
            }
        }, placement);
    }

    private void run(ServerPlayerGameMode mode, Runnable action, Function<UseOnContext, InteractionResult> placement) {
        if (ACTIVE.get() != null) throw new IllegalStateException("Nested ship interaction");
        Scope scope = new Scope(this, mode, placement);
        ACTIVE.set(scope);
        try {
            action.run();
        } finally {
            ACTIVE.remove();
        }
    }

    static void projectEntity(Entity entity, Ship.Pose pose, Vec3 position, Vec3 shipVelocity) {
        Vec3 velocity = entity.getDeltaMovement();
        Vec3 direction = pose.toWorld(velocity.x, velocity.y, velocity.z).subtract(pose.x(), pose.y(), pose.z());
        entity.moveTo(position, entity.getYRot() - (float) Math.toDegrees(pose.yaw()), entity.getXRot());
        entity.setDeltaMovement(direction.add(shipVelocity));
    }

    public static ShipInteraction forMode(ServerPlayerGameMode mode) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.mode() == mode ? scope.interaction() : null;
    }

    public static Function<UseOnContext, InteractionResult> placementFor(ServerPlayerGameMode mode) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.mode() == mode ? scope.placement() : null;
    }

    static boolean hasItemTarget() {
        return ITEM_HIT.get() != null;
    }

    public static BlockHitResult itemHit(Level level, Player player) {
        Scope scope = ACTIVE.get();
        if (scope == null || scope.interaction().player() != player || scope.interaction().backing() != level) return null;
        return ITEM_HIT.get();
    }

    public static BlockPos permissionTarget(ServerLevel level, Player player, BlockPos stored) {
        Scope scope = ACTIVE.get();
        if (scope == null) return stored;
        ShipInteraction ship = scope.interaction();
        if (ship.player() != player || ship.backing() != level
            || ShipyardCircuit.sameWorldAt(level, stored) != ship.circuit()) return stored;
        BlockPos local = ship.circuit().fromBacking(stored);
        return BlockPos.containing(ship.pose().toWorld(local.getX() + .5, local.getY() + .5, local.getZ() + .5));
    }

    public static boolean isBackingUpdate(ServerCommonPacketListenerImpl listener, ClientboundBlockUpdatePacket update) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.interaction().player().connection == listener
            && scope.interaction().validatedTarget(update.getPos());
    }
}
