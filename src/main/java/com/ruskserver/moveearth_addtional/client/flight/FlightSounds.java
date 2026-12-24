package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.client.flight.effects.PressureEffects;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.FlightPackets;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import com.ruskserver.moveearth_addtional.flight.FlightVisualPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightSounds {
    private static final SoundEvent ENGINE = sound("flight_engine");
    private static final SoundEvent WIND = sound("flight_wind");
    private static final SoundEvent BUFFET = sound("flight_buffet");
    private static final SoundEvent PRESSURE = sound("pressure_wind");
    private static double pilotSpeed;
    private static final int MAX_EXTERNAL = 8;
    private static final int TIMEOUT = 14;
    private static final Map<BlockPos, Exterior> nearby = new HashMap<>();
    private static ClientLevel world;
    private static Loop engine, wind, buffet, pressure;
    private static int tick, lastData, pilot = -1;
    private static FlightMix.Cockpit mix;

    private static SoundEvent sound(String id) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, id));
    }

    private static final class Exterior {
        int received;
        int generation;
        Vec3 center;
        FlightMix.Voice voice;
        Loop loop;
    }

    static void pilot(FlightPackets.Telemetry data) {
        changeWorld(Minecraft.getInstance().level);
        pilot = data.seat();
        lastData = tick;
        pilotSpeed = FlightMix.airspeed((data.settings() & 1) != 0, data.speed(), data.climb());
        mix = FlightMix.cockpit((data.settings() & 1) != 0, data.speed(), data.climb(), data.incidence(),
                data.stall(), data.powered() ? data.output() : 0, data.boostersBurning() > 0);
    }

    /** Aggregate active nozzles once per server exhaust update, not per frame. */
    public static void exhaust(FlightVisualPackets.Exhaust packet, int generation) {
        changeWorld(Minecraft.getInstance().level);
        if (world == null || !world.dimension().location().equals(packet.dimension())) return;
        if (packet.jets().isEmpty()) {
            var entry = nearby.get(packet.anchor());
            if (entry != null && entry.generation == generation) entry.received = tick - TIMEOUT;
            return;
        }
        double x=0, y=0, z=0, sum=0;
        int peak = 0;
        boolean booster = false;
        for (var jet : packet.jets()) {
            int power = jet.output();
            x += (jet.cell().getX()+.5)*power;
            y += (jet.cell().getY()+.5)*power;
            z += (jet.cell().getZ()+.5)*power;
            sum += power;
            peak = Math.max(peak, power);
            booster |= jet.rocket();
        }
        if (sum <= 0) return;
        var entry = nearby.computeIfAbsent(packet.anchor(), ignored -> new Exterior());
        if (entry.generation != generation) {
            stop(entry.loop);
            entry.loop = null;
        }
        entry.generation = generation;
        entry.received = tick;
        entry.center = new Vec3(x/sum,y/sum,z/sum);
        entry.voice = FlightMix.engine(peak/255.0, booster);
    }

    @SubscribeEvent
    public static void update(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        changeWorld(game.level);
        if (world == null || game.player == null || game.isPaused()) return;
        tick++;
        FlightSeat seat = game.player.getVehicle() instanceof FlightSeat s ? s : null;
        boolean current = seat != null && seat.getId() == pilot && tick - lastData < TIMEOUT;
        if (!current) mix = null;
        engine = drive(engine, ENGINE, mix == null ? null : mix.engine(), null);
        wind = drive(wind, WIND, mix == null ? null : mix.wind(), null);
        buffet = drive(buffet, BUFFET, mix == null ? null : mix.buffet(), null);
        float flow = current ? PressureEffects.strength(pilotSpeed) : 0;
        pressure = drive(pressure, PRESSURE, new FlightMix.Voice(.48f*flow,.82f+.31f*flow), null);
        PressureEffects.tick(world, current ? seat.cockpit() : null, pilotSpeed);

        BlockPos own = seat == null ? null : LunarClient.renderFrame(seat.cockpit(),1)
                .map(LunarClient.RenderFrame::backingOrigin).orElse(null);
        int playing = 0;
        for (var source : nearby.values()) if (source.loop != null) playing++;
        var iterator = nearby.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var source = entry.getValue();
            boolean stale = tick - source.received >= TIMEOUT;
            Vec3 position = null;
            if (!stale && !entry.getKey().equals(own) && (source.loop != null || playing < MAX_EXTERNAL)) {
                var frame = LunarClient.renderFrame(entry.getKey(), 1).orElse(null);
                if (frame != null && frame.backingOrigin().equals(entry.getKey())) {
                    var point = frame.transform().toWorld(source.center);
                    if (point.distanceToSqr(game.player.position()) < 96*96) position = point;
                }
            }
            boolean running = source.loop != null;
            source.loop = drive(source.loop, ENGINE, position == null ? null : source.voice, position);
            if (running != (source.loop != null)) playing += running ? -1 : 1;
            if (stale && source.loop == null) iterator.remove();
        }
    }

    private static Loop drive(Loop loop, SoundEvent event, FlightMix.Voice voice, Vec3 point) {
        var game = Minecraft.getInstance();
        var manager = game.getSoundManager();
        if (loop != null && (loop.isStopped() || tick - loop.created > 20 && !manager.isActive(loop))) {
            stop(loop);
            loop = null;
        }
        if (voice == null || voice.gain() < .002f) {
            if (loop != null) loop.target = 0;
        } else if (loop == null) {
            if (game.options.getSoundSourceVolume(SoundSource.BLOCKS) == 0
                    || game.options.getSoundSourceVolume(SoundSource.MASTER) == 0) return null;
            loop = new Loop(event, voice, point);
            manager.play(loop);
        } else loop.set(voice, point);
        return loop;
    }

    private static void stop(Loop loop) {
        if (loop != null) Minecraft.getInstance().getSoundManager().stop(loop);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { changeWorld(null); }

    private static void changeWorld(ClientLevel next) {
        if (world == next) return;
        stop(engine);
        stop(wind);
        stop(buffet);
        stop(pressure);
        nearby.values().forEach(source -> stop(source.loop));
        nearby.clear();
        engine = wind = buffet = pressure = null;
        mix = null;
        pilot = -1;
        world = next;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        final int created = FlightSounds.tick;
        float target, tone;

        Loop(SoundEvent event, FlightMix.Voice voice, Vec3 point) {
            super(event, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            looping = true;
            relative = point == null;
            attenuation = relative ? Attenuation.NONE : Attenuation.LINEAR;
            volume = .001f;
            pitch = voice.pitch();
            set(voice, point);
        }

        void set(FlightMix.Voice voice, Vec3 point) {
            target = voice.gain();
            tone = voice.pitch();
            if (point != null) {
                x = point.x;
                y = point.y;
                z = point.z;
            }
        }

        @Override public void tick() {
            volume += (target - volume) * (target > volume ? .17f : .24f);
            pitch += (tone - pitch) * .12f;
            if (target == 0 && volume < .002f) stop();
        }
    }
}
