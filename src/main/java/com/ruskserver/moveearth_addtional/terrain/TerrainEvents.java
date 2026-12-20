package com.ruskserver.moveearth_addtional.terrain;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

public final class TerrainEvents {
    private TerrainEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TerrainEvents::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        var sky = event.getServer().overworld();
        if (!SkyIslandDensity.isSky(sky)) return;
        var border = sky.getWorldBorder();
        if (border.getSize() >= 59_999_968) border.setSize(16384);
        MidMonument.prepareSpawn(sky);
    }
}
