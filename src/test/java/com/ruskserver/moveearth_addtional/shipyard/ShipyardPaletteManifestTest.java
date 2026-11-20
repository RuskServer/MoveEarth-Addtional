package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipyardPaletteManifestTest {
    private final ShipyardPalettePolicy policy=ShipyardPalettePolicy.CURRENT;
    @Test void supportedModsAllowUnpricedNewPartsWithoutAnotherBlockWhitelist() {
        for(String id:List.of("simulated:swivel_bearing","simulated:steering_wheel","simulated:docking_connector",
                "create:mechanical_bearing","create:mechanical_piston","create:redstone_link",
                "create:previously_unlisted_future_machine","createdieselgenerators:huge_diesel_engine"))
            assertTrue(policy.allows(id),id);
        assertFalse(policy.allows("unapproved_mod:machine"));
        assertFalse(policy.allows("malformed"));
    }
    @Test void blacklistExcludesStorageAmmoCreativeAndWorldInfrastructure() {
        for(String id:List.of("minecraft:chest","minecraft:barrel","minecraft:shulker_box","minecraft:hopper",
                "minecraft:furnace","minecraft:command_block","minecraft:bedrock","minecraft:diamond_ore",
                "create:item_vault","create:fluid_tank","create:creative_motor","create:raw_zinc_block",
                "createbigcannons:he_shell","createbigcannons:powder_charge","createbigcannons:autocannon_ammo_container",
                "createdieselgenerators:oil_barrel","moveearth_addtional:shipyard_workbench","moveearth_addtional:territory_core"))
            assertFalse(policy.allows(id),id);
    }
    @Test void pricesDoNotGrantBlockPermission() {
        var sample=new ShipyardPalettePolicy(Set.of("create"),Map.of("create:chest","storage"),Map.of("other:machine",ShipyardPrice.Grade.EXPENSIVE));
        assertFalse(sample.allows("other:machine"));assertFalse(sample.allows("create:chest"));assertTrue(sample.allows("create:machine_without_price"));
    }
    @Test void dedicatedWarehouseAndPvpAcquisitionCannotBeBypassedByShipyardParts() {
        for(String id:List.of("create:blaze_burner","create:lit_blaze_burner","minecraft:nether_wart")) {
            assertFalse(policy.allows(id));assertEquals("progression_reward",policy.blockedBlocks().get(id));
        }
        assertTrue(policy.allows("aeronautics:adjustable_burner"));
        assertTrue(policy.allows("createdieselgenerators:diesel_engine"));
    }
}
