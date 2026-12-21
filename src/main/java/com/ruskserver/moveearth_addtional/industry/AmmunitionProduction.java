package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;

/**
 * Scales ammunition batches continuously with shell size.
 * Load is max(1, caliber / 80, casing / 400), stored here as an integer scaled by 400.
 */
final class AmmunitionProduction {
    private static final int LOAD_SCALE = 400;
    private static final int NOMINAL_BATCH = 8;
    private static final int CALIBER_SCALE = LOAD_SCALE / 80;
    private static final int LOAD_EIGHTHS = 8;
    private static final int MATERIAL_SCALE = LOAD_SCALE * LOAD_EIGHTHS;

    static int load(AmmunitionDesign design) {
        return Math.max(LOAD_SCALE, Math.max(design.caliber() * CALIBER_SCALE, design.casing()));
    }

    static int batchSize(AmmunitionDesign design) {
        int load = load(design);
        int batch = (int) ((2L * NOMINAL_BATCH * LOAD_SCALE + load) / (2L * load));
        return Math.clamp(batch, 1, NOMINAL_BATCH);
    }

    static SteamOrdnance.ProductionMaterials materials(AmmunitionDesign design) {
        int load = load(design);
        int batch = batchSize(design);
        // Base per-shot materials in eighths: shell 2 (piercing 3), charge 1 (burst 1.5).
        int shells = design.kind() == AmmunitionDesign.Kind.PIERCING ? 24 : 16;
        int charge = design.kind() == AmmunitionDesign.Kind.BURST ? 12 : 8;
        return new SteamOrdnance.ProductionMaterials(
                Math.ceilDiv(shells * load * batch, MATERIAL_SCALE),
                Math.ceilDiv(charge * load * batch, MATERIAL_SCALE), 0);
    }

    private AmmunitionProduction() {}
}
