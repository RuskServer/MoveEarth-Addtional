package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.Kind;

/** Persistent bit IDs are independent of display order. Editing overrides never change the saved mask. */
final class WorldMapLayers {
    enum Layer {
        GRID(0), CLAIMS(1), BOUNDARY(2), CAPITALS(3), OUTPOSTS(4), PLANTS(5), VAULTS(12),
        PLAYERS(6), VEHICLES(7), SELF(8), NOTES(9), PERSONAL(10), SHARED(11);

        final int mask;
        final String key;
        Layer(int bit) {
            mask = 1 << bit;
            key = "layer_" + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private int hidden;
    private int required;

    WorldMapLayers(int hidden) { this.hidden = hidden; }
    int mask() { return hidden; }
    void reset() { hidden = 0; }
    boolean locked(Layer layer) { return (required & layer.mask) != 0; }
    boolean show(Layer layer) { return locked(layer) || (hidden & layer.mask) == 0; }
    void toggle(Layer layer) {
        if (!locked(layer)) hidden ^= layer.mask;
    }
    void editing(boolean land, boolean paint) {
        required = (land ? Layer.GRID.mask | Layer.CLAIMS.mask : 0)
                | (paint ? Layer.NOTES.mask | Layer.PERSONAL.mask | Layer.SHARED.mask : 0);
    }
    boolean feature(Kind kind) {
        return show(switch (kind) {
            case CLAIM -> Layer.CLAIMS;
            case CAPITAL -> Layer.CAPITALS;
            case OUTPOST -> Layer.OUTPOSTS;
            case PLANT -> Layer.PLANTS;
        });
    }
}
