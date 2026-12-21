package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AmmunitionProductionTest {
    private static AmmunitionDesign standard(int caliber, int casing) {
        return new AmmunitionDesign(caliber, casing, AmmunitionDesign.Kind.STANDARD, AmmunitionDesign.Tracer.OFF);
    }

    @Test void defaultRoundKeepsExistingBatchAndMaterials() {
        var design = AmmunitionDesign.DEFAULT;
        assertEquals(8, AmmunitionProduction.batchSize(design));
        var materials = AmmunitionProduction.materials(design);
        assertEquals(16, materials.first());
        assertEquals(8, materials.second());
        assertEquals(0, materials.third());
    }

    @Test void materialsScaleContinuouslyAcrossOldBatchBoundaries() {
        assertCase(81, 401, 8, 17, 9);
        assertCase(100, 500, 6, 15, 8);
        assertCase(160, 800, 4, 16, 8);
        assertCase(161, 400, 4, 17, 9);
        assertCase(320, 1600, 2, 16, 8);
        assertCase(321, 1600, 2, 17, 9);
        assertCase(460, 2400, 1, 12, 6);
    }

    private static void assertCase(int caliber, int casing, int batch, int shells, int charge) {
        var design = standard(caliber, casing);
        assertEquals(batch, AmmunitionProduction.batchSize(design));
        var materials = AmmunitionProduction.materials(design);
        assertEquals(shells, materials.first());
        assertEquals(charge, materials.second());
        assertEquals(0, materials.third());
    }

    @Test void specializedKindsKeepTheirBaseRatios() {
        var defaultPiercing = new AmmunitionDesign(73, 340, AmmunitionDesign.Kind.PIERCING, AmmunitionDesign.Tracer.OFF);
        var defaultBurst = new AmmunitionDesign(73, 340, AmmunitionDesign.Kind.BURST, AmmunitionDesign.Tracer.OFF);
        assertEquals(24, AmmunitionProduction.materials(defaultPiercing).first());
        assertEquals(8, AmmunitionProduction.materials(defaultPiercing).second());
        assertEquals(16, AmmunitionProduction.materials(defaultBurst).first());
        assertEquals(12, AmmunitionProduction.materials(defaultBurst).second());
        for (int[] size : new int[][]{{73, 340}, {161, 400}, {460, 2400}}) {
            int caliber = size[0], casing = size[1];
            var piercing = new AmmunitionDesign(caliber, casing, AmmunitionDesign.Kind.PIERCING, AmmunitionDesign.Tracer.OFF);
            var burst = new AmmunitionDesign(caliber, casing, AmmunitionDesign.Kind.BURST, AmmunitionDesign.Tracer.OFF);
            int batch = AmmunitionProduction.batchSize(piercing);
            assertEquals(batch, AmmunitionProduction.batchSize(burst));
            int load = AmmunitionProduction.load(piercing);
            var piercingMaterials = AmmunitionProduction.materials(piercing);
            var burstMaterials = AmmunitionProduction.materials(burst);
            assertEquals(Math.ceilDiv(24 * load * batch, 3200), piercingMaterials.first());
            assertEquals(Math.ceilDiv(8 * load * batch, 3200), piercingMaterials.second());
            assertEquals(Math.ceilDiv(16 * load * batch, 3200), burstMaterials.first());
            assertEquals(Math.ceilDiv(12 * load * batch, 3200), burstMaterials.second());
        }
    }

    @Test void everyValidSizeReturnsBoundedBatchAndPositiveMaterials() {
        for (int caliber = 20; caliber <= 460; caliber += 5) {
            for (int casing = 60; casing <= 2400; casing += 50) {
                for (var kind : AmmunitionDesign.Kind.values()) {
                    var design = new AmmunitionDesign(caliber, casing, kind, AmmunitionDesign.Tracer.OFF);
                    int batch = AmmunitionProduction.batchSize(design);
                    assertTrue(batch >= 1 && batch <= 8);
                    var materials = AmmunitionProduction.materials(design);
                    assertTrue(materials.first() > 0);
                    assertTrue(materials.second() > 0);
                    assertEquals(0, materials.third());
                }
            }
        }
    }
}
