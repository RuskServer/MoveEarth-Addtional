package com.ruskserver.lunar;

import com.ruskserver.lunar.network.ShipPackets;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(LunarMod.ID)
public final class LunarMod {
    public static final String ID = "lunar";

    public LunarMod(IEventBus modBus, ModContainer container) {
        modBus.addListener(ShipPackets::register);
        container.registerConfig(ModConfig.Type.CLIENT, LunarConfig.CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, LunarConfig.SERVER_SPEC);
    }
}
