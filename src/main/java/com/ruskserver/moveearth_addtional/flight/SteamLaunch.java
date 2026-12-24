package com.ruskserver.moveearth_addtional.flight;

public final class SteamLaunch {
    static final int HOLD = 20;
    public static final int MAX_RAILS = 128;
    public static final int MAX_STEAM = capacity(MAX_RAILS);

    static int capacity(int rails) { return 40 + rails * 12; }

    // Work grows with stroke and steam pressure. Limit the light-airframe speed smoothly.
    static double speed(int rails, double mass, int charge) {
        double pressure = Math.clamp((double) charge / capacity(rails),0,1);
        double work = 2 * 10500 * rails * pressure;
        return 2 * Math.sqrt(work / (Math.max(1,mass) + work / (90 * 90)));
    }

    // Retain the deck-relative launch speed against initial drag without adding a second kick.
    record Assist(long start, net.minecraft.world.phys.Vec3 direction, double deckSpeed, double speed) {
        static final int TICKS = 15;

        double acceleration(long now, double forwardSpeed) {
            long age = now - start;
            double relative = forwardSpeed - deckSpeed;
            if (age < 1 || age > TICKS || relative <= 0 || relative >= speed) return 0;
            double remaining = (TICKS + 1 - age) / (double) TICKS;
            return Math.min((speed - relative) * 20, speed * remaining);
        }
    }

    private boolean blocked;
    void obstructed() {
        blocked=true;
        ticks=0;
    }
    boolean blocked() { return blocked; }

    private long last = Long.MIN_VALUE;
    private int ticks;
    void input(long now, boolean held) {
        if (!held) {
            ticks = 0;
            blocked = false;
        } else if (blocked) return;
        else if (last != now) ticks = last != Long.MIN_VALUE && now - last <= 2 ? Math.min(HOLD,ticks+1) : 1;
        last = now;
    }
    int progress(long now) { return last==Long.MIN_VALUE || now-last > 1 ? 0 : ticks; }
    boolean ready(long now,int rails,int charge) {
        return progress(now) >= HOLD && charge >= capacity(rails)/2;
    }
}
