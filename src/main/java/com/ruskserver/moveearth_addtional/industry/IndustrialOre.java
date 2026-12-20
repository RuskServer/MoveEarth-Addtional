package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/** Raw ores handled by the steam crusher and washer. */
enum IndustrialOre {
    IRON(true), COPPER(true), GOLD(true),
    TIN(false), BAUXITE(false), LEAD(false), ZINC(false), NICKEL(false),
    CHROMITE(false), TUNGSTEN(false), PHOSPHATE(false);

    private final boolean vanilla;
    private final String material = name().toLowerCase(Locale.ROOT);

    IndustrialOre(boolean vanilla) {
        this.vanilla = vanilla;
    }

    ResourceLocation rawItem() {
        return ResourceLocation.fromNamespaceAndPath(vanilla ? "minecraft" : Moveearth_addtional.MODID, "raw_" + material);
    }

    boolean hasOreBlocks() {
        return vanilla;
    }

    String material() {
        return material;
    }

    String dust() {
        return material + "_dust";
    }

    String dirtyDust() {
        return "dirty_" + dust();
    }
}
