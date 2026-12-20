package com.ruskserver.lunar.mixin.entity;

import java.util.List;
import java.util.function.Predicate;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ShipRespawnMixin {
    // Existing player saves use this key for their ship respawn point.
    @Unique private static final String SHIP_BED = "moveearth_deck_bed";

    @Inject(method = "isReachableBedBlock", at = @At("HEAD"), cancellable = true)
    private void bedReachOnShip(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        var player = (ServerPlayer) (Object) this;
        Vec3 visible = ShipyardCircuit.projectPosition(player.serverLevel(), Vec3.atBottomCenterOf(pos));
        if (visible != null) {
            Vec3 delta = player.position().subtract(visible);
            result.setReturnValue(Math.abs(delta.x) <= 3 && Math.abs(delta.y) <= 2 && Math.abs(delta.z) <= 3);
        }
    }

    @Redirect(method = "lambda$startSleepInBed$13", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> checkNearShipBed(Level level, Class<T> type, AABB box, Predicate<? super T> filter) {
        List<T> entities = ShipyardCircuit.visibleEntities(level, type, box, filter);
        return entities == null ? level.getEntitiesOfClass(type, box, filter) : entities;
    }

    @Inject(method = "setRespawnPosition", at = @At("RETURN"))
    private void rememberShipBed(ResourceKey<Level> dimension, BlockPos pos, float angle, boolean forced,
                                 boolean notify, CallbackInfo callback) {
        var player = (ServerPlayer) (Object) this;
        var data = player.getPersistentData();
        CompoundTag persist = data.getCompound(Player.PERSISTED_NBT_TAG);
        var ship = ShipyardCircuit.identityAt(player.server.getLevel(dimension), pos);
        if (ship == null) persist.remove(SHIP_BED);
        else persist.putUUID(SHIP_BED, ship);
        data.put(Player.PERSISTED_NBT_TAG, persist);
    }

    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private void checkShipBed(boolean alive, DimensionTransition.PostDimensionTransition after,
                              CallbackInfoReturnable<DimensionTransition> result) {
        var player = (ServerPlayer) (Object) this;
        var saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.hasUUID(SHIP_BED)) return;
        ServerLevel level = player.server.getLevel(player.getRespawnDimension());
        if (!saved.getUUID(SHIP_BED).equals(ShipyardCircuit.identityAt(level, player.getRespawnPosition()))) {
            result.setReturnValue(DimensionTransition.missingRespawnBlock(player.server.overworld(), player, after));
        }
    }

    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("RETURN"), cancellable = true)
    private void spawnAtShipBed(boolean alive, DimensionTransition.PostDimensionTransition after,
                                CallbackInfoReturnable<DimensionTransition> result) {
        var player = (ServerPlayer) (Object) this;
        var transition = result.getReturnValue();
        if (transition.missingRespawnBlock() || player.getRespawnPosition() == null) return;
        Vec3 visible = ShipyardCircuit.projectPosition(transition.newLevel(), transition.pos());
        if (visible == null) return;
        float yaw = ShipyardCircuit.projectYaw(transition.newLevel(), player.getRespawnPosition(), transition.yRot());
        result.setReturnValue(new DimensionTransition(transition.newLevel(), visible, transition.speed(),
            yaw, transition.xRot(), after));
    }
}
