package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.s2.governance.DistrictBorder;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class DistrictEntryMixin {
    @Shadow public ServerPlayer player;
    @Shadow private Vec3 awaitingPositionFromClient;
    @Inject(method="handleMovePlayer",at=@At("HEAD"),cancellable=true)
    private void moveearth$beforeEntry(ServerboundMovePlayerPacket packet,CallbackInfo ci){
        if(!player.server.isSameThread()||!packet.hasPosition()||player.isPassenger()||awaitingPositionFromClient!=null)return;
        Vec3 from=player.position();
        Vec3 to=new Vec3(packet.getX(from.x),packet.getY(from.y),packet.getZ(from.z));
        if(from.distanceToSqr(to)<=1024&&DistrictBorder.reject(player,from,to))ci.cancel();
    }
}
