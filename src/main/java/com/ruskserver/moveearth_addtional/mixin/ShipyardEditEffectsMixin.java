package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardEditTransaction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve ordinary broadcasts and relay only the design actor's missing, normally predicted effects. */
@Mixin(ServerLevel.class)
public abstract class ShipyardEditEffectsMixin {
    @WrapOperation(method={
            "playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
            "levelEvent(Lnet/minecraft/world/entity/player/Player;ILnet/minecraft/core/BlockPos;I)V"},
            at=@At(value="INVOKE",target="Lnet/minecraft/server/players/PlayerList;broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V"))
    private void moveearth$relayDesignFeedback(PlayerList players,Player excluded,double x,double y,double z,double radius,
                                              ResourceKey<Level> dimension,Packet<?> packet,Operation<Void> original) {
        ShipyardEditTransaction.relayOwnEffect((ServerLevel)(Object)this,excluded,packet);
        original.call(players,excluded,x,y,z,radius,dimension,packet);
    }
}
