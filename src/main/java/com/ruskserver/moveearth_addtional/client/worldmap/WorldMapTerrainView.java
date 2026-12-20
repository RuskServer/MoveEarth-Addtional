package com.ruskserver.moveearth_addtional.client.worldmap;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

final class WorldMapTerrainView {
    private static final int MAX_TILES = 160;
    // Offer rate stays below the server budget (burst 8, refill 2/tick) so requests are never
    // dropped into the retry timeout, and in-flight matches the dedicated server's per-player cap.
    private static final int MAX_IN_FLIGHT = 8;
    private static final int BURST = 3;
    private static final int BURST_INTEGRATED = 2;
    private static final long RETRY_MS = 8_000;
    private static final long REFRESH_MS = 20_000;
    private static final long REQUEST_TIMEOUT_MS = 2_500;
    private static final LinkedHashMap<Key, Image> IMAGES = new LinkedHashMap<>(32, 0.75f, true);
    private static final Map<Key, Long> PENDING = new HashMap<>();
    private static ClientPacketListener owner;
    private final ResourceLocation dimension;
    private int ticks;

    private record Key(ResourceLocation dimension, Tile tile) {}
    private record Image(ResourceLocation texture, int[] pixels, long retryAt) {}
    private record Candidate(Tile tile, long rank) {}

    WorldMapTerrainView(ResourceLocation dimension, ClientPacketListener connection) {
        this.dimension = dimension;
        if (owner != connection) {
            clear();
            owner = connection;
        }
    }

    private static Tile tileAt(double x, double z, int detail) {
        int span = new Tile(0, 0, detail).span();
        return new Tile(Mth.floor(x / span), Mth.floor(z / span), detail);
    }

    void tick(WorldMapViewport view, int width, int height) {
        ticks++;
        var game = Minecraft.getInstance();
        var connection = game.getConnection();
        if (ticks % 2 != 0 || connection == null || connection != owner || !connection.hasChannel(TerrainRequest.TYPE)) return;
        long now = Util.getMillis();
        PENDING.values().removeIf(sent -> now - sent >= REQUEST_TIMEOUT_MS);
        int inFlight = pendingCount();
        int budget = Math.min(game.hasSingleplayerServer() ? BURST_INTEGRATED : BURST, MAX_IN_FLIGHT - inFlight);
        if (budget <= 0) return;
        int detail = WorldMapTileLayout.detail(view.scale(), width, height, MAX_DETAIL, MAX_TILES - 32);
        budget = request(view, width, height, detail, budget, now);
        // Idle bandwidth only: warm the neighbouring zoom levels so a wheel turn often hits the
        // cache. Kept off integrated servers (their sampling runs on the main thread) and always
        // leaves half the in-flight slots and a third of the texture cache for interactive work.
        if (budget > 0 && !game.hasSingleplayerServer() && pendingCount() < MAX_IN_FLIGHT / 2
                && IMAGES.size() < MAX_TILES - 32) {
            if (detail < MAX_DETAIL) request(view, width, height, detail + 1, 1, now);
            if (detail > MIN_DETAIL) request(view, width, height, detail - 1, 1, now);
        }
    }

    private int pendingCount() {
        int count = 0;
        for (Key key : PENDING.keySet()) if (key.dimension().equals(dimension)) count++;
        return count;
    }

    /** Sends up to {@code budget} requests, missing tiles first and then closest to the center. */
    private int request(WorldMapViewport view, int width, int height, int detail, int budget, long now) {
        Tile first = tileAt(view.blockX(0, width), view.blockZ(0, height), detail);
        Tile last = tileAt(view.blockX(width, width), view.blockZ(height, height), detail);
        Tile center = tileAt(view.blockX(width / 2.0, width), view.blockZ(height / 2.0, height), detail);
        var candidates = new ArrayList<Candidate>(32);
        for (int iz = first.z(); iz <= last.z(); iz++) {
            for (int ix = first.x(); ix <= last.x(); ix++) {
                Tile tile = new Tile(ix, iz, detail);
                if (!tile.valid()) continue;
                var key = new Key(dimension, tile);
                Image available = IMAGES.get(key);
                if (PENDING.containsKey(key) || available != null && available.retryAt() > now) continue;
                int distance = Math.abs(ix - center.x()) + Math.abs(iz - center.z());
                candidates.add(new Candidate(tile, available == null ? distance : (1L << 32) + distance));
            }
        }
        if (candidates.isEmpty()) return budget;
        candidates.sort(Comparator.comparingLong(Candidate::rank));
        int sent = 0;
        for (Candidate candidate : candidates) {
            if (sent >= budget) break;
            PENDING.put(new Key(dimension, candidate.tile()), now);
            PacketDistributor.sendToServer(new TerrainRequest(dimension, candidate.tile()));
            sent++;
        }
        return budget - sent;
    }

    static void accept(TerrainPage page) {
        var game = Minecraft.getInstance();
        var key = new Key(page.dimension(), page.tile());
        if (owner == null || owner != game.getConnection() || PENDING.remove(key) == null) return;
        long retryAt = Util.getMillis() + (page.complete() ? REFRESH_MS : RETRY_MS);
        var old = IMAGES.get(key);
        int[] colors = page.pixels();
        if (old != null && !page.complete() && game.hasSingleplayerServer()) {
            // Integrated servers only sample nearby chunks. Keep terrain obtained on earlier visits.
            colors = colors.clone();
            for (int i = 0; i < colors.length; i++) if (colors[i] == 0) colors[i] = old.pixels()[i];
        }
        if (old != null && Arrays.equals(old.pixels(), colors)) {
            IMAGES.put(key, new Image(old.texture(), old.pixels(), retryAt));
            return;
        }
        if (old != null) Minecraft.getInstance().getTextureManager().release(old.texture());
        var pixels = new NativeImage(TILE_SIDE, TILE_SIDE, true);
        for (int z = 0; z < TILE_SIDE; z++) {
            for (int x = 0; x < TILE_SIDE; x++) {
                int argb = colors[z * TILE_SIDE + x];
                int abgr = (argb & 0xFF00FF00) | (argb & 0xFF) << 16 | (argb >>> 16 & 0xFF);
                pixels.setPixelRGBA(x, z, abgr);
            }
        }
        var texture = Minecraft.getInstance().getTextureManager().register("moveearth_world_map", new DynamicTexture(pixels));
        IMAGES.put(key, new Image(texture, colors, retryAt));
        if (IMAGES.size() > MAX_TILES) {
            game.getTextureManager().release(IMAGES.pollFirstEntry().getValue().texture());
        }
    }

    void render(GuiGraphics graphics, WorldMapViewport view, int width, int height) {
        int detail = WorldMapTileLayout.detail(view.scale(), width, height, MAX_DETAIL, MAX_TILES - 32);
        // Keep neighboring zoom levels behind the current level while its tiles arrive.
        for (int pass = MAX_DETAIL; pass >= MIN_DETAIL; pass--) {
            if (pass != detail) renderLevel(graphics, view, width, height, pass);
        }
        renderLevel(graphics, view, width, height, detail);
    }

    private void renderLevel(GuiGraphics graphics, WorldMapViewport view, int width, int height, int lod) {
        for (var entry : IMAGES.entrySet()) {
            if (!dimension.equals(entry.getKey().dimension())) continue;
            Tile tile = entry.getKey().tile();
            if (tile.detail() != lod) continue;
            int span = tile.span();
            int left = view.x(tile.x() * span, width), top = view.z(tile.z() * span, height);
            int right = view.x((tile.x() + 1) * span, width), bottom = view.z((tile.z() + 1) * span, height);
            if (right <= 0 || bottom <= 0 || left >= width || top >= height || right <= left || bottom <= top) continue;
            graphics.blit(entry.getValue().texture(), left, top, right - left, bottom - top,
                    0, 0, TILE_SIDE, TILE_SIDE, TILE_SIDE, TILE_SIDE);
        }
    }

    static void clear() {
        if (owner == null) return;
        var textures = Minecraft.getInstance().getTextureManager();
        IMAGES.values().forEach(image -> textures.release(image.texture()));
        IMAGES.clear();
        PENDING.clear();
        owner = null;
    }
}
