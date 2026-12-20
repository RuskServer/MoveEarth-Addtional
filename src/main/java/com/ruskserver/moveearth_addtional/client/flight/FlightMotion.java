package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.config.ClientDisplayConfig;
import com.ruskserver.moveearth_addtional.flight.FlightAtmosphere;
import com.ruskserver.moveearth_addtional.flight.FlightPackets;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

final class FlightMotion {
    private static FlightSeat owner;
    private static int updated, ignition;
    private static boolean burning;
    private static double target, speed, oldSpeed, burn, oldBurn, impulse, yaw, density;
    private static double oldPull, pull, oldTurn, turn;
    private static float heading;

    static void receive(FlightSeat seat, FlightPackets.Telemetry data) {
        double next = FlightMix.airspeed((data.settings() & 1) != 0, data.speed(), data.climb());
        if (!Double.isFinite(next) || !Float.isFinite(data.heading()) || !Float.isFinite(data.altitude())) return;
        int dt = seat.tickCount - updated;
        if (seat != owner || dt > 16) {
            owner = seat;
            speed = oldSpeed = burn = oldBurn = impulse = yaw = 0;
            oldPull = pull = oldTurn = turn = 0;
            burning = false;
            ignition = seat.tickCount - 20;
        } else if (dt > 0) {
            impulse = Math.clamp((next-target)*.25/dt,-1,1);
            yaw = Math.clamp(Mth.wrapDegrees(heading-data.heading())/dt,-2,2);
        }
        density = FlightAtmosphere.density(data.altitude());
        updated = seat.tickCount;
        heading = data.heading();
        target = next;
        if (!burning && data.boostersBurning()>0) ignition = updated;
        burning = data.boostersBurning()>0;
    }

    static void tick(FlightSeat seat) {
        if (owner == null) return;
        if (seat != owner) {
            owner = null;
            return;
        }
        if (Minecraft.getInstance().isPaused()) return;
        if (seat.tickCount-updated > 12) {
            target = 0;
            burning = false;
        }
        oldSpeed = speed;
        oldBurn = burn;
        speed += (target-speed)*.32;
        burn = burning ? 1 : burn*.73;
        if (burn < .001) burn = 0;
        oldPull = pull;
        oldTurn = turn;
        pull += (impulse-pull)*.35;
        turn += (yaw-turn)*.35;
        impulse *= .83;
        yaw *= .86;
    }

    static FlightResponse current() {
        var mc = Minecraft.getInstance();
        if (owner == null || mc.player == null || mc.player.getVehicle()!=owner || mc.getCameraEntity()!=mc.player)
            return FlightResponse.NONE;
        double t = mc.getTimer().getGameTimeDeltaPartialTick(false);
        return FlightResponse.at(Mth.lerp(t,oldSpeed,speed),density, owner.tickCount-ignition+t,
                Mth.lerp(t,oldBurn,burn), Mth.lerp(t,oldPull,pull), Mth.lerp(t,oldTurn,turn),
                ClientDisplayConfig.FLIGHT_MOTION.get());
    }
}
