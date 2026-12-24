package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

final class CannonEffectBroadcast {
    private static final int MUZZLE_RANGE_SQUARED = 192 * 192;
    private static final int IMPACT_RANGE_SQUARED = 128 * 128;

    private CannonEffectBroadcast() {}

    private static void distant(ServerPlayer viewer,net.minecraft.world.phys.Vec3 point,int caliber,int delay,boolean impact) {
        if(viewer.position().distanceToSqr(point)>600*600 ||
                !viewer.connection.hasChannel(CannonEffectPackets.DistantFlash.TYPE)) return;
        PacketDistributor.sendToPlayer(viewer,new CannonEffectPackets.DistantFlash(
                viewer.level().dimension().location(),point,caliber,delay,impact));
    }

    static boolean withinTraceRange(Vec3 viewer, Vec3 start, Vec3 end) {
        var path = end.subtract(start);
        double lengthSq = path.lengthSqr();
        double t = lengthSq == 0 ? 0 : Math.clamp(viewer.subtract(start).dot(path) / lengthSq, 0, 1);
        return viewer.distanceToSqr(start.add(path.scale(t))) <= 600 * 600;
    }

    static void ricochet(ServerLevel level, Vec3 point, Vec3 end, Ricochet bounce) {
        level.playSound(null,point.x,point.y,point.z,SoundEvents.SHIELD_BLOCK,SoundSource.BLOCKS,1.4f,1.7f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,9,.09,.09,.09,.14);
        if (point.distanceToSqr(end) < .01) return;
        var trace = new CannonEffectPackets.DistantRound(level.dimension().location(),point,end,
                CannonShotProfile.from(bounce.design()));
        for (var viewer : level.players()) {
            if (withinTraceRange(viewer.position(),point,end)
                    && viewer.connection.hasChannel(CannonEffectPackets.DistantRound.TYPE))
                PacketDistributor.sendToPlayer(viewer,trace);
        }
    }

    static void send(ServerLevel level, BlockPos anchor, Integer generation, CannonVolley events) {
        var shots = events.shots;
        var impacts = events.impacts;
        var batch = new ArrayList<CannonEffectPackets.GunShot>();
        var hits = new ArrayList<CannonEffectPackets.CannonImpact>();
        for (var viewer : level.players()) {
            boolean full = viewer.connection.hasChannel(CannonEffectPackets.FullGunEffects.TYPE);
            boolean tuned = viewer.connection.hasChannel(CannonEffectPackets.TunedGunEffects.TYPE);
            boolean custom = generation == null ? viewer.connection.hasChannel(CannonEffectPackets.GroundEffects.TYPE)
                    : full || tuned || viewer.connection.hasChannel(CannonEffectPackets.GunEffects.TYPE);
            for (var shot : shots) {
                if (viewer.position().distanceToSqr(shot.muzzle()) > MUZZLE_RANGE_SQUARED
                        && viewer.position().distanceToSqr(shot.endpoint()) > IMPACT_RANGE_SQUARED) {
                    if (viewer.connection.hasChannel(CannonEffectPackets.DistantRound.TYPE)) {
                        if (withinTraceRange(viewer.position(), shot.muzzle(), shot.endpoint())) {
                            PacketDistributor.sendToPlayer(viewer, new CannonEffectPackets.DistantRound(
                                    level.dimension().location(), shot.muzzle(), shot.endpoint(), shot.profile()));
                        }
                    } else {
                        distant(viewer, shot.muzzle(), shot.profile().caliber(), 0, false);
                    }
                    continue;
                }
                if (!custom) {
                    sendFallback(level, viewer, shot);
                    continue;
                }
                batch.add(shot);
                if (batch.size() == CannonEffectPackets.GunEffects.BATCH_SIZE) {
                    sendBatch(level, anchor, generation, viewer, batch, full, tuned);
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                sendBatch(level, anchor, generation, viewer, batch, full, tuned);
                batch.clear();
            }
            if (!impacts.isEmpty() && viewer.connection.hasChannel(CannonEffectPackets.CannonImpacts.TYPE)) {
                sendImpacts(level, viewer, impacts, hits);
            }
        }
    }

    private static void sendFallback(ServerLevel level, ServerPlayer viewer, CannonEffectPackets.GunShot shot) {
        var muzzle = shot.muzzle();
        var profile = shot.profile();
        if (viewer.position().distanceToSqr(muzzle) < 32 * 32) {
            var sound = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.FIREWORK_ROCKET_BLAST);
            viewer.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, muzzle.x, muzzle.y, muzzle.z,
                    profile.volume(), profile.pitch(), level.random.nextLong()));
        }
        level.sendParticles(viewer, ParticleTypes.FLASH, false, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        if (profile.smokeScale() > .8) {
            double spread = .18 * profile.flashScale();
            level.sendParticles(viewer, ParticleTypes.LARGE_SMOKE, false, muzzle.x, muzzle.y, muzzle.z,
                    (int) (3 * profile.smokeScale()), spread, .12, spread, .025);
        }
        var path = shot.endpoint().subtract(muzzle);
        int count = Math.clamp((int) Math.ceil(path.length() / 6), 1, 12);
        for (int i = 1; i <= count; i++) {
            var point = muzzle.add(path.scale((double) i / count));
            level.sendParticles(viewer, ParticleTypes.CRIT, false, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }

    static void resolved(ServerLevel level,List<CannonEffectPackets.CannonImpact> impacts) {
        if (impacts.isEmpty()) return;
        var batch = new ArrayList<CannonEffectPackets.CannonImpact>();
        for (var viewer : level.players()) if (viewer.connection.hasChannel(CannonEffectPackets.CannonImpacts.TYPE))
            sendImpacts(level,viewer,impacts,batch);
    }

    private static void sendImpacts(ServerLevel level, ServerPlayer viewer, List<CannonEffectPackets.CannonImpact> impacts,
                                    List<CannonEffectPackets.CannonImpact> batch) {
        var dimension = level.dimension().location();
        for (var impact : impacts) {
            if (viewer.position().distanceToSqr(impact.position()) > IMPACT_RANGE_SQUARED) {
                distant(viewer,impact.position(),impact.caliber(),impact.delayMillis(),true);
                continue;
            }
            batch.add(impact);
            if (batch.size() == CannonEffectPackets.GunEffects.BATCH_SIZE) {
                PacketDistributor.sendToPlayer(viewer, new CannonEffectPackets.CannonImpacts(dimension, List.copyOf(batch)));
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            PacketDistributor.sendToPlayer(viewer, new CannonEffectPackets.CannonImpacts(dimension, List.copyOf(batch)));
            batch.clear();
        }
    }

    private static void sendBatch(ServerLevel level, BlockPos anchor, Integer generation, ServerPlayer viewer, List<CannonEffectPackets.GunShot> shots,
                                  boolean full, boolean tuned) {
        var volley = new CannonEffectPackets.GunEffects(level.dimension().location(), anchor,
                generation == null ? 0 : generation, List.copyOf(shots));
        if (generation == null) {
            PacketDistributor.sendToPlayer(viewer, new CannonEffectPackets.GroundEffects(volley));
        } else if (full) {
            PacketDistributor.sendToPlayer(viewer, new CannonEffectPackets.FullGunEffects(volley));
        } else if (tuned) {
            PacketDistributor.sendToPlayer(viewer, new CannonEffectPackets.TunedGunEffects(volley));
        } else {
            PacketDistributor.sendToPlayer(viewer, volley);
        }
    }
}
