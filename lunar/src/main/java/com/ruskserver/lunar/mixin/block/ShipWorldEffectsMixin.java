package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerLevel.class)
abstract class ShipWorldEffectsMixin {
    @Redirect(method = {
        "playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
        "levelEvent"
    }, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V"),
        require = 2)
    private void sendShipEffect(PlayerList players, Player except, double x, double y, double z, double radius,
                                ResourceKey<Level> dimension, Packet<?> packet) {
        var level = (ServerLevel) (Object) this;
        Vec3 stored = packet instanceof ClientboundLevelEventPacket event
            ? Vec3.atCenterOf(event.getPos()) : new Vec3(x, y, z);
        Vec3 visible = ShipyardCircuit.projectPosition(level, stored);
        if (visible == null) {
            players.broadcast(except, x, y, z, radius, dimension, packet);
            return;
        }

        Packet<?> projected = packet;
        if (packet instanceof ClientboundSoundPacket sound) {
            projected = new ClientboundSoundPacket(sound.getSound(), sound.getSource(), visible.x, visible.y, visible.z,
                sound.getVolume(), sound.getPitch(), sound.getSeed());
        } else if (packet instanceof ClientboundLevelEventPacket event) {
            projected = new ClientboundLevelEventPacket(event.getType(), BlockPos.containing(visible),
                event.getData(), event.isGlobalEvent());
        }
        // The player who initiated ship use did not run a local block action.
        players.broadcast(null, visible.x, visible.y, visible.z, radius, dimension, projected);
    }
}
