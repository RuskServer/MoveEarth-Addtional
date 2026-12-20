package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class FlightSeatClient {
    private FlightSeatClient() {}

    public static Optional<Vec3> anchor(FlightSeat seat, float partialTick) {
        return LunarClient.renderFrame(seat.cockpit(), partialTick).flatMap(frame ->
                seat.backingAnchor().map(point -> frame.transform().toWorld(
                        point.subtract(Vec3.atLowerCornerOf(frame.backingOrigin())))));
    }

    public static Vec3 renderCorrection(Entity rider, float partialTick) {
        if (!(rider.getVehicle() instanceof FlightSeat seat)) return Vec3.ZERO;
        return anchor(seat, partialTick).map(world -> {
            var offset = seat.getPassengerRidingPosition(rider).subtract(seat.position())
                    .subtract(rider.getVehicleAttachmentPoint(seat));
            var vanilla = new Vec3(Mth.lerp(partialTick, rider.xOld, rider.getX()),
                    Mth.lerp(partialTick, rider.yOld, rider.getY()), Mth.lerp(partialTick, rider.zOld, rider.getZ()));
            return world.add(offset).subtract(vanilla);
        }).orElse(Vec3.ZERO);
    }
}
