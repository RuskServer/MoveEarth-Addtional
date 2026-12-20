package com.ruskserver.moveearth_addtional.compat.mekanism;

import com.ruskserver.moveearth_addtional.config.ConfigFileLayout;
import com.ruskserver.moveearth_addtional.config.MekanismBalanceConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

public final class MekanismCompat {
    private MekanismCompat() {}

    public static boolean coreLoaded() {
        return ModList.get().isLoaded(MekanismRecipePolicy.CORE_NAMESPACE);
    }

    public static void register(ModContainer container) {
        boolean core = coreLoaded();
        boolean generators = ModList.get().isLoaded(MekanismRecipePolicy.GENERATORS_NAMESPACE);
        if (core || generators || ModList.get().isLoaded("mekanismtools")) {
            NeoForge.EVENT_BUS.register(MekanismRuntimeRestrictionEvents.class);
        }
        if (core || generators) NeoForge.EVENT_BUS.register(MekanismRecipeHandler.class);
        if (!core) return;

        container.registerConfig(ModConfig.Type.SERVER, MekanismBalanceConfig.SPEC,
                ConfigFileLayout.WORLD + "mekanism.toml");
        NeoForge.EVENT_BUS.register(MekanismCableUpgradeEvents.class);
        NeoForge.EVENT_BUS.register(MekaSuitHeavyShield.class);
        NeoForge.EVENT_BUS.register(CarriedUraniumRadiation.class);
    }
}
