package com.ruskserver.lunar.network;

import com.ruskserver.lunar.physics.LunarPhysics.Rotation;
import com.ruskserver.lunar.physics.LunarPhysics.Vec;
import com.ruskserver.lunar.ship.Ship.Pose;
import net.minecraft.network.RegistryFriendlyByteBuf;

final class PoseCodec {
    public static void write(RegistryFriendlyByteBuf buffer, Pose pose) {
        buffer.writeDouble(pose.x());
        buffer.writeDouble(pose.y());
        buffer.writeDouble(pose.z());
        Rotation rotation = pose.rotation();
        Vec v = rotation.v();
        buffer.writeDouble(rotation.w());
        buffer.writeDouble(v.x());
        buffer.writeDouble(v.y());
        buffer.writeDouble(v.z());
    }

    public static Pose read(RegistryFriendlyByteBuf buffer) {
        double x = buffer.readDouble();
        double y = buffer.readDouble();
        double z = buffer.readDouble();
        double w = buffer.readDouble();
        double vx = buffer.readDouble();
        double vy = buffer.readDouble();
        double vz = buffer.readDouble();
        return new Pose(x, y, z, new Rotation(w, new Vec(vx, vy, vz)));
    }
}
