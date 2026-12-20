package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayDeque;

final class CannonReports {
    private static final int MAX_REPORTS = 256;
    private static final ArrayDeque<Report> PENDING = new ArrayDeque<>();

    private static final SoundEvent FIELD_REPORT = report("cannon_report_075");
    private static final SoundEvent[] REPORTS = new SoundEvent[45];

    static {
        for (int index = 0; index < REPORTS.length - 1; index++) {
            int caliber = 20 + 10 * index;
            REPORTS[index] = report("cannon_report_" + (caliber < 100 ? "0" : "") + caliber);
        }
        REPORTS[REPORTS.length - 1] = report("siege_cannon_fire");
    }
    private record Report(BlockPos anchor, int generation, CannonEffectPackets.GunShot shot, long received) {}

    private CannonReports() {}

    static void queue(CannonEffectPackets.GunEffects volley, CannonEffectPackets.GunShot shot, long received) {
        if (PENDING.size() >= MAX_REPORTS) PENDING.removeFirst();
        PENDING.addLast(new Report(volley.anchor(), volley.generation(), shot, received));
    }

    static boolean pending() { return !PENDING.isEmpty(); }

    static void clear() { PENDING.clear(); }

    static void play(ClientLevel level, int renderTick) {
        while (!PENDING.isEmpty()) {
            var report = PENDING.removeFirst();
            if (Util.getMillis() - report.received() > 500) continue;
            var round = report.shot();
            var muzzle = round.muzzle();
            var hull = VehicleRenderFrame.attachedHull(report.anchor(), report.generation(), renderTick);
            if (hull != null) muzzle = hull.transform().toWorld(round.localMuzzle());
            var profile = round.profile();
            float pitch = .98f + level.random.nextFloat() * .04f;
            level.playLocalSound(muzzle.x, muzzle.y, muzzle.z, cannonReport(profile.caliber()),
                    SoundSource.PLAYERS, profile.volume(), pitch, false);
        }
    }

    private static SoundEvent report(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, name));
    }

    private static SoundEvent cannonReport(int caliber) {
        if (caliber >= 73 && caliber <= 77) return FIELD_REPORT;
        // Use the nearest baked blend and play one positional sound per shot.
        return REPORTS[(caliber - 20 + 5) / 10];
    }

}
