package com.ruskserver.moveearth_addtional.plant;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class PlantCaptureBossBars {
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private PlantCaptureBossBars() { }

    static void update(UUID plant, String name, int elapsed, int duration, boolean contested,
                       List<ServerPlayer> viewers) {
        var bar = BARS.computeIfAbsent(plant, ignored -> new ServerBossEvent(Component.empty(),
                BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS));
        var title = contested ? "bossbar_contested" : "bossbar_capture";
        bar.setName(PlantService.text(title, name, Math.max(0, duration - elapsed)));
        bar.setColor(contested ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
        bar.setProgress(Math.clamp((float) elapsed / Math.max(1, duration), 0, 1));
        for (var previous : List.copyOf(bar.getPlayers())) {
            if (!viewers.contains(previous)) bar.removePlayer(previous);
        }
        viewers.forEach(bar::addPlayer);
    }

    static void remove(UUID plant) {
        var bar = BARS.remove(plant);
        if (bar != null) bar.removeAllPlayers();
    }

    static void clear() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
    }
}
