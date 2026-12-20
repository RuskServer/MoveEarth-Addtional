package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;

/** Read-only preview. Selection and confirmation belong to the world map. */
public final class HubMapPreview {
    private final WorldMapViewport view = new WorldMapViewport(0, 0);
    private final WorldMapOverlay overlay = new WorldMapOverlay(new WorldMapLayers(WorldMapLayers.Layer.PLANTS.mask));
    private final List<Feature> incoming = new ArrayList<>();
    private WorldMapTerrainView terrain;
    private ResourceLocation dimension;
    private int cooldown;
    private long fingerprint;
    // Negative IDs keep late replies separate from the full map's requests.
    private static int sequence;
    private int request;

    public HubMapPreview() {
        view.zoom(0, 0, 0, 0, -2);
    }

    public void tick(Minecraft mc, Rect bounds) {
        var connection = mc.getConnection();
        if (connection == null || mc.level == null || mc.player == null || !connection.hasChannel(Request.TYPE)) return;
        var current = mc.level.dimension().location();
        if (!current.equals(dimension)) {
            dimension = current;
            terrain = new WorldMapTerrainView(current, connection);
            overlay.replace("", List.of(), List.of());
            cooldown = 0;
            fingerprint = 0;
        }
        var position = VehicleSpace.worldPosition(mc.level, mc.player.position());
        view.center(position.x,position.z);
        terrain.tick(view, bounds.width(), bounds.height());
        if (--cooldown <= 0) {
            cooldown = 100;
            incoming.clear();
            request = --sequence;
            PacketDistributor.sendToServer(new Request(dimension, request, fingerprint));
        }
    }

    public void accept(Page page) {
        if (request != page.requestId() || !page.dimension().equals(dimension)) return;
        for (var feature : page.features()) if (feature.kind() != Kind.PLANT) incoming.add(feature);
        if (page.last()) {
            overlay.replace(page.home(), incoming, List.of());
            fingerprint = page.fingerprint();
            incoming.clear();
        }
    }

    public void draw(GuiGraphics g, Rect bounds) {
        if (terrain == null) return;
        int w = bounds.width(), h = bounds.height();
        g.enableScissor(bounds.x(), bounds.y(), bounds.right(), bounds.bottom());
        g.pose().pushPose();
        try {
            g.pose().translate(bounds.x(), bounds.y(), 0);
            terrain.render(g, view, w, h);
            overlay.renderLand(g, view, w, h);
            overlay.renderMarkers(g, Minecraft.getInstance().font, view, w, h);
            g.fill(w/2-3,h/2-3,w/2+4,h/2+4,0xff112432);
            g.fill(w/2-2,h/2-2,w/2+3,h/2+3,0xff70dcff);
        } finally {
            g.pose().popPose();
            g.disableScissor();
        }
    }
}
