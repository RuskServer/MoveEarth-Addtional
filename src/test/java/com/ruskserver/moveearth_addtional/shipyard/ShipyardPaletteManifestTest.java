package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipyardPaletteManifestTest {
    private final ShipyardPalettePolicy policy=ShipyardPalettePolicy.CURRENT;
    @Test void supportedModsAllowUnpricedNewPartsWithoutAnotherBlockWhitelist() {
        for(String id:List.of("minecraft:lever","minecraft:birch_planks","minecraft:iron_block"))
            assertTrue(policy.allows(id),id);
        for(String id:List.of("simulated:swivel_bearing","create:mechanical_bearing",
                "createdieselgenerators:huge_diesel_engine","aeronautics:adjustable_burner"))
            assertFalse(policy.allows(id),id);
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
    @Test void tracksAreFunctionalAndPricesDoNotGrantBlockPermission() {
        for(String size:List.of("small","medium","large"))for(String type:List.of("phys_track_","suspension_track_")) {
            String id="moveearth_addtional:"+type+size;
            assertTrue(policy.allows(id));assertEquals(ShipyardPrice.Grade.FUNCTIONAL,policy.priceOverrides().get(id));
        }
        var sample=new ShipyardPalettePolicy(Set.of("create"),Map.of("create:chest","storage"),Map.of("other:machine",ShipyardPrice.Grade.EXPENSIVE));
        assertFalse(sample.allows("other:machine"));assertFalse(sample.allows("create:chest"));assertTrue(sample.allows("create:machine_without_price"));
    }
    @Test void dedicatedWarehouseAndPvpAcquisitionCannotBeBypassedByShipyardParts() {
        for(String id:List.of("minecraft:nether_wart")) {
            assertFalse(policy.allows(id));assertEquals("progression_reward",policy.blockedBlocks().get(id));
        }
        assertFalse(policy.allows("aeronautics:adjustable_burner"));
        assertFalse(policy.allows("createdieselgenerators:diesel_engine"));
    }
    @Test void perWorldRulesOverrideModsWithoutUnlockingBundledExclusions() {
        var mod=ShipyardPaletteSettings.Scope.MOD;
        var block=ShipyardPaletteSettings.Scope.BLOCK;
        var allow=ShipyardPaletteSettings.Rule.ALLOW;
        var deny=ShipyardPaletteSettings.Rule.DENY;
        var settings=ShipyardPaletteSettings.DEFAULT.change(mod,"loconautics",allow)
                .change(block,"loconautics:brake",deny)
                .change(mod,"minecraft",deny)
                .change(block,"minecraft:stone",allow)
                .change(block,"minecraft:chest",allow)
                .change(mod,"moveearth_addtional",deny);
        assertFalse(settings.allows("loconautics:controller"));
        assertFalse(settings.allows("loconautics:brake"));
        assertTrue(settings.allows("minecraft:stone"));
        assertFalse(settings.allows("minecraft:granite"));
        assertFalse(settings.allows("minecraft:chest"));
        assertTrue(settings.allows(ShipyardPaletteSettings.VEHICLE_CORE));
        assertSame(settings,settings.change(mod,"minecraft",deny));
        assertTrue(settings.change(mod,"minecraft",ShipyardPaletteSettings.Rule.DEFAULT).allows("minecraft:granite"));
        assertFalse(ShipyardPaletteSettings.DEFAULT.allows("loconautics:controller"));
    }
}
