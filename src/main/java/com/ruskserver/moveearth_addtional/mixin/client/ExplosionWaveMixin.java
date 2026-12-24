package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.flight.effects.PressureEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ExplosionWaveMixin {
    @Inject(method="handleExplosion", at=@At("RETURN"))
    private void moveearth$pressure(ClientboundExplodePacket packet, CallbackInfo ci) {
        if (packet.getPower() >= 6)
            PressureEffects.blast(Minecraft.getInstance().level,
                    new Vec3(packet.getX(),packet.getY(),packet.getZ()),packet.getPower());
    }

    // Large magazine cook-offs and arena kills use a single emitter without an explosion packet.
    @Inject(method="handleParticleEvent", at=@At("RETURN"))
    private void moveearth$burst(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        if (packet.getParticle() == ParticleTypes.EXPLOSION_EMITTER && packet.getCount()==1
                && packet.getMaxSpeed()==0 && packet.getXDist()==0 && packet.getYDist()==0 && packet.getZDist()==0)
            PressureEffects.blast(Minecraft.getInstance().level,
                    new Vec3(packet.getX(),packet.getY(),packet.getZ()),6);
    }
}
