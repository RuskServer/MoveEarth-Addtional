package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.CannonShotProfile;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;

import java.util.LinkedHashMap;

/** Short-lived visual offsets. The server owns all physics and never reads this cache. */
public final class CannonMotion {
    private static final LinkedHashMap<BlockPos, Pulse> ACTIVE = new LinkedHashMap<>();
    private record Pulse(long start, double distance) {}

    private CannonMotion() {}

    public static void clear() { ACTIVE.clear(); }

    public static void play(BlockPos key, CannonShotProfile profile, long time) {
        ACTIVE.putLast(key, new Pulse(time, Math.min(.24, .04 + .05 * profile.flashScale())));
        if (ACTIVE.size() > 512) ACTIVE.pollFirstEntry();
    }

    static double curve(long age) {
        if (age <= 0 || age >= 330) return 0;
        if (age < 50) return 1 - Math.pow(1 - age / 50., 2);
        double t = (age - 50) / 280.;
        return 1 - t * t * (3 - 2 * t);
    }

    static double offset(BlockPos key) {
        var pulse = ACTIVE.get(key);
        if (pulse == null) return 0;
        long age = Util.getMillis() - pulse.start;
        if (age >= 330) ACTIVE.remove(key);
        return pulse.distance * curve(age);
    }
}
