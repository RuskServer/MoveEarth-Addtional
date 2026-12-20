package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.Set;

public final class WorldMapClient {
    private static ClientPacketListener draftConnection;
    private static ResourceLocation draftDimension;
    private static final Set<Long> DRAFT = new LinkedHashSet<>();
    private WorldMapClient() {}

    public static void open(Minecraft minecraft) {
        openClaims(minecraft, null);
    }

    public static void openClaims(Minecraft minecraft, net.minecraft.client.gui.screens.Screen parent) {
        openClaims(minecraft,parent,null);
    }

    public static void openClaims(Minecraft minecraft, net.minecraft.client.gui.screens.Screen parent,
                                  net.minecraft.core.BlockPos focus) {
        var level = minecraft.level;
        var connection = minecraft.getConnection();
        if (level == null || minecraft.player == null || connection == null) return;
        if (level.dimension().equals(PvpMatchManager.ARENA) || level.dimension().equals(ShipyardService.DESIGN)) {
            minecraft.player.displayClientMessage(MoveEarthMessage.warning(WorldMapScreen.label("unavailable")), true);
        } else if (!connection.hasChannel(WorldMapPackets.Request.TYPE)
                || !connection.hasChannel(WorldMapPackets.TerrainRequest.TYPE)) {
            minecraft.player.displayClientMessage(MoveEarthMessage.warning(WorldMapScreen.label("server_required")), true);
        } else {
            var dimension = level.dimension().location();
            if (draftConnection != connection || !dimension.equals(draftDimension)) {
                DRAFT.clear();
                draftConnection = connection;
                draftDimension = dimension;
            }
            var position = focus == null ? VehicleSpace.worldPosition(level, minecraft.player.position())
                    : focus.getCenter();
            var map = new WorldMapScreen(position, dimension, connection, DRAFT);
            if (parent != null) map.claimFrom(parent);
            minecraft.setScreen(map);
        }
    }

    /** Opens the existing chunk selector and returns its draft to the treaty editor on Esc. */
    public static void selectDistrict(Minecraft minecraft,net.minecraft.client.gui.screens.Screen parent,
            long[] initial,String dimension,java.util.function.BiConsumer<String,long[]> done){
        if(minecraft.level==null||minecraft.player==null||minecraft.getConnection()==null)return;
        var current=minecraft.level.dimension().location();
        var selected=new LinkedHashSet<Long>();
        if(current.toString().equals(dimension))for(long chunk:initial)selected.add(chunk);
        var position=VehicleSpace.worldPosition(minecraft.level,minecraft.player.position());
        minecraft.setScreen(new WorldMapScreen(position,current,minecraft.getConnection(),selected)
                .districtSelection(()->{
                    done.accept(current.toString(),selected.stream().mapToLong(Long::longValue).sorted().toArray());
                    minecraft.setScreen(parent);
                }));
    }

    public static void reviewDistrict(Minecraft minecraft,net.minecraft.client.gui.screens.Screen parent,long[] chunks,String dimension){
        if(minecraft.level==null||minecraft.getConnection()==null||!minecraft.level.dimension().location().toString().equals(dimension))return;
        var draft=new LinkedHashSet<Long>();for(long chunk:chunks)draft.add(chunk);
        var pos=minecraft.player==null?net.minecraft.world.phys.Vec3.ZERO:minecraft.player.position();
        minecraft.setScreen(new WorldMapScreen(pos,minecraft.level.dimension().location(),minecraft.getConnection(),draft)
                .districtReview(()->minecraft.setScreen(parent)));
    }

    public static void disconnect() {
        WorldMapTerrainView.clear();
        draftConnection = null;
        draftDimension = null;
        DRAFT.clear();
    }

    public static void accept(WorldMapPackets.Page page) {
        var screen = screen();
        if (screen != null) screen.accept(page);
        else if (Minecraft.getInstance().screen instanceof com.ruskserver.moveearth_addtional.client.S2HubScreen hub)
            hub.acceptLand(page);
    }

    public static void vaults(WorldMapPackets.VaultPage page) {
        var screen = screen();
        if (screen != null) screen.acceptVaults(page);
    }

    public static void plantResources(WorldMapPackets.PlantResourcePage page) {
        var screen = screen();
        if (screen != null) screen.acceptPlantResources(page);
    }

    public static void capitalLand(WorldMapPackets.CapitalLandPage page) {
        var screen = screen();
        if (screen != null) screen.acceptCapitalLand(page);
    }

    public static void markers(WorldMapPackets.MarkerPage page) {
        var screen = screen();
        if (screen != null) screen.acceptMarkers(page);
    }

    public static void quote(WorldMapPackets.Quote quote) {
        var screen = screen();
        if (screen != null) screen.quote(quote);
    }

    public static void feedback(WorldMapPackets.Feedback packet) {
        var screen = screen();
        if (screen != null) screen.feedback(packet);
    }

    public static void terrain(WorldMapPackets.TerrainPage packet) {
        WorldMapTerrainView.accept(packet);
    }

    private static WorldMapScreen screen() {
        return switch (Minecraft.getInstance().screen) {
            case WorldMapScreen map -> map;
            case WorldMapNoteScreen note -> note.map();
            case null, default -> null;
        };
    }
}
