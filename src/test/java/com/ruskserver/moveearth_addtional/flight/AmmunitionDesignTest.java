package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class AmmunitionDesignTest {
    @Test void preservesCustomDimensionsTypeAndTracer() {
        var design = new AmmunitionDesign(127, 621, AmmunitionDesign.Kind.BURST, AmmunitionDesign.Tracer.CYAN);
        assertEquals(design, AmmunitionDesign.read(design.save()));
    }

    @Test void decoderAcceptsCannonLimitsAndRejectsInvalidSettings() {
        assertNotNull(AmmunitionDesign.decode(20, 2400, 0, 2));
        assertNotNull(AmmunitionDesign.decode(460, 60, 2, 0));
        assertNull(AmmunitionDesign.decode(461, 60, 0, 0));
        assertNull(AmmunitionDesign.decode(20, 59, 0, 0));
        assertNull(AmmunitionDesign.decode(20, 60, 3, 0));
        assertNull(AmmunitionDesign.decode(20, 60, 0, 3));
        assertNull(AmmunitionDesign.read(new CompoundTag()));
    }
}
