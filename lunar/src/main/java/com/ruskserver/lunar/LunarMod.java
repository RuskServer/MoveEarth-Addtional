package com.ruskserver.lunar;

import com.ruskserver.lunar.network.ShipPackets;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(LunarMod.ID)
public final class LunarMod {
    public static final String ID = "lunar";

    public LunarMod(IEventBus modBus) {
        modBus.addListener(ShipPackets::register);
    }
}
