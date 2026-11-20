package com.ruskserver.moveearth_addtional.network;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.network.common.registration.NationPayloads;
import com.ruskserver.moveearth_addtional.network.common.registration.SiegePayloads;
import com.ruskserver.moveearth_addtional.network.common.registration.MarketPayloads;
import com.ruskserver.moveearth_addtional.network.common.registration.VehiclePayloads;
import com.ruskserver.moveearth_addtional.network.common.registration.OtherPayloads;
import com.ruskserver.moveearth_addtional.network.common.registration.PvpPayloads;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD)
public class ModMessages {
    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        // Preserve v3.7 payload compatibility; new capital-management channels are optional and separately versioned.
        final PayloadRegistrar registrar = event.registrar("3.7");
        com.ruskserver.moveearth_addtional.plant.PlantPackets.register(registrar);
        NationPayloads.register(registrar);
        SiegePayloads.register(registrar);
        MarketPayloads.register(registrar);
        VehiclePayloads.register(registrar);
        com.ruskserver.moveearth_addtional.shipyard.ShipyardPackets.register(registrar);
        OtherPayloads.register(registrar);
        PvpPayloads.register(registrar);
    }
}
