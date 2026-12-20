package com.ruskserver.moveearth_addtional.client.worldmap;

/** Keeps the visible terrain inside the texture budget, including partial tiles at the edges. */
final class WorldMapTileLayout {
    private WorldMapTileLayout() { }

    static int detail(double scale, int width, int height, int maximumDetail, int tileBudget) {
        int detail = 0;
        while (detail < maximumDetail) {
            double pixelSize = (1 << detail) * scale;
            double span = 32 * pixelSize;
            long columns = (long) Math.ceil(width / span) + 1;
            long rows = (long) Math.ceil(height / span) + 1;
            if (pixelSize >= 1.6 && columns * rows <= tileBudget) break;
            detail++;
        }
        return detail;
    }
}
