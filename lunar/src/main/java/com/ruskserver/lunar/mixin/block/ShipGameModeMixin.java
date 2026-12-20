package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipServer;

import com.ruskserver.lunar.ship.ShipInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerPlayerGameMode.class)
abstract class ShipGameModeMixin {
    @Redirect(method = "useItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"),
        require = 2)
    private InteractionResult useOnShip(ItemStack stack, UseOnContext context) {
        var placement = ShipInteraction.placementFor((ServerPlayerGameMode) (Object) this);
        return placement == null ? stack.useOn(context) : placement.apply(context);
    }

    @Redirect(method = {"handleBlockBreakAction", "incrementDestroyProgress"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;level()Lnet/minecraft/world/level/Level;"), require = 3)
    private Level shipBreakLevel(ServerPlayer player) {
        var ship = ShipInteraction.forMode((ServerPlayerGameMode) (Object) this);
        return ship == null ? player.level() : ship.backing();
    }

    @Redirect(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;canInteractWithBlock(Lnet/minecraft/core/BlockPos;D)Z"))
    private boolean shipBreakReach(ServerPlayer player, BlockPos pos, double padding) {
        var ship = ShipInteraction.forMode((ServerPlayerGameMode) (Object) this);
        // ShipServer has already checked the actual reach via a ray cast in the play dimension.
        return ship == null ? player.canInteractWithBlock(pos, padding) : ship.validatedTarget(pos);
    }

    @Redirect(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/common/CommonHooks;onLeftClickBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket$Action;)Lnet/neoforged/neoforge/event/entity/player/PlayerInteractEvent$LeftClickBlock;"))
    private LeftClickBlock shipLeftClick(Player player, BlockPos pos, Direction face, Action action) {
        var ship = ShipInteraction.forMode((ServerPlayerGameMode) (Object) this);
        if (ship == null) return CommonHooks.onLeftClickBlock(player, pos, face, action);
        var event = new LeftClickBlock(player, pos, face, LeftClickBlock.Action.convert(action)) {
            @Override
            public Level getLevel() {
                return ship.backing();
            }
        };
        return NeoForge.EVENT_BUS.post(event);
    }
}
