package com.ruskserver.moveearth_addtional.tracks.client;

import com.ruskserver.moveearth_addtional.ModSounds;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.tracks.TrackBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.IdentityHashMap;
import java.util.Map;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class TrackSounds {
    private static final Map<TrackBlockEntity, RunningSound> SOUNDS = new IdentityHashMap<>();

    private TrackSounds() { }

    public static void update(TrackBlockEntity wheel) {
        Minecraft minecraft = Minecraft.getInstance();
        if (SOUNDS.containsKey(wheel) || !owner(wheel) || TrackSoundMotion.volume(wheel.beltSpeed) == 0
                || minecraft.player == null) return;
        Vec3 center = position(wheel);
        if (center.distanceToSqr(minecraft.player.position()) > 32 * 32) return;
        RunningSound sound = new RunningSound(wheel);
        SOUNDS.put(wheel, sound);
        minecraft.getSoundManager().play(sound);
    }

    private static boolean owner(TrackBlockEntity wheel) {
        return !wheel.isRemoved() && wheel.getLevel() == Minecraft.getInstance().level
                && !wheel.loopPositions.isEmpty() && wheel.loopPositions.getFirst().equals(wheel.getBlockPos())
                && wheel.getLevel().getBlockEntity(wheel.getBlockPos()) == wheel;
    }

    private static Vec3 position(TrackBlockEntity wheel) {
        Vec3 center = Vec3.ZERO;
        for (var pos : wheel.loopPositions) center = center.add(Vec3.atCenterOf(pos));
        center = wheel.loopPositions.isEmpty() ? Vec3.atCenterOf(wheel.getBlockPos())
                : center.scale(1.0 / wheel.loopPositions.size());
        return com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace.worldPosition(wheel.getLevel(), center);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var iterator = SOUNDS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (!owner(entry.getKey()) || entry.getValue().isStopped()) {
                Minecraft.getInstance().getSoundManager().stop(entry.getValue());
                iterator.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        for (RunningSound sound : SOUNDS.values()) Minecraft.getInstance().getSoundManager().stop(sound);
        SOUNDS.clear();
    }

    private static final class RunningSound extends AbstractTickableSoundInstance {
        private final TrackBlockEntity wheel;

        private RunningSound(TrackBlockEntity wheel) {
            super(ModSounds.TRACK_RUNNING.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.wheel = wheel;
            looping = true;
            delay = 0;
            volume = 0.001F;
            pitch = TrackSoundMotion.pitch(wheel.beltSpeed);
            move();
        }

        private void move() {
            Vec3 center = position(wheel);
            x = center.x;
            y = center.y;
            z = center.z;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft minecraft = Minecraft.getInstance();
            if (!owner(wheel) || minecraft.player == null) {
                finish();
                return;
            }
            move();
            if (minecraft.player.position().distanceToSqr(x, y, z) > 40 * 40) {
                finish();
                return;
            }
            float target = TrackSoundMotion.volume(wheel.beltSpeed);
            volume += (target - volume) * (target > volume ? 0.15F : 0.25F);
            pitch += (TrackSoundMotion.pitch(wheel.beltSpeed) - pitch) * 0.10F;
            if (target == 0 && volume < 0.002F) finish();
        }

        private void finish() {
            stop();
            SOUNDS.remove(wheel, this);
        }
    }
}
