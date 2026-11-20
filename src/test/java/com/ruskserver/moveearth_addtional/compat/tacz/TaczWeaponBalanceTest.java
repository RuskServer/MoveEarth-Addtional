package com.ruskserver.moveearth_addtional.compat.tacz;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TaczWeaponBalanceTest {
    private static String id(String value) { return value; }
    private static JsonObject json(String value) { return JsonParser.parseString(value).getAsJsonObject(); }
    private static JsonObject gun(String id, JsonObject data) {
        return TaczWeaponBalance.apply("GUN_DATA", Map.of(id(id), data)).get(id(id)).getAsJsonObject();
    }

    @Test void longRangeCurveIsScaledWithBaseDamageWithoutMutatingThePack() {
        var original = json("""
                {"rpm":151,"ammo_amount":5,"aim_time":0.37,"bullet":{"damage":75,
                "extra_damage":{"armor_ignore":0.75,"head_shot_multiplier":2.5,
                "damage_adjust":[{"distance":75,"damage":75},{"distance":"infinite","damage":50}]}}}
                """);
        var copy = gun("tacz:m95_data", original);
        var bullet = copy.getAsJsonObject("bullet");
        var extra = bullet.getAsJsonObject("extra_damage");
        assertEquals(34, bullet.get("damage").getAsDouble(), 1e-6);
        assertEquals(50.0 * 34 / 75, extra.getAsJsonArray("damage_adjust").get(1).getAsJsonObject().get("damage").getAsDouble(), 1e-6);
        assertEquals("infinite", extra.getAsJsonArray("damage_adjust").get(1).getAsJsonObject().get("distance").getAsString());
        assertEquals(.55, extra.get("armor_ignore").getAsDouble());
        assertEquals(2, extra.get("head_shot_multiplier").getAsDouble());
        assertEquals(.40, copy.get("aim_time").getAsDouble());
        assertEquals(5, copy.get("ammo_amount").getAsInt());
        assertEquals(75, original.getAsJsonObject("bullet").get("damage").getAsDouble());
        assertEquals(copy, gun("tacz:m95_data", copy), "Reloading normalized data must not compound the nerf");
    }

    @Test void machineGunBudgetIncludesFasterAndStrongerFireModes() {
        var copy = gun("tacz:m249_data", json("""
                {"rpm":750,"aim_time":0.15,"ammo_amount":75,"bullet":{"damage":14,
                "extra_damage":{"armor_ignore":0.8,"head_shot_multiplier":2.5}},
                "fire_mode_adjust":{"auto":{"rpm":450,"damage":5,"armor_ignore":0.3,"head_shot_multiplier":1}}}
                """));
        var extra = copy.getAsJsonObject("bullet").getAsJsonObject("extra_damage");
        var mode = copy.getAsJsonObject("fire_mode_adjust").getAsJsonObject("auto");
        double damage = copy.getAsJsonObject("bullet").get("damage").getAsDouble();
        assertTrue(damage * 750 / 60 <= 110 + 1e-6);
        assertTrue((damage + mode.get("damage").getAsDouble()) * 1200 / 60 <= 110 + 1e-6);
        assertTrue(extra.get("armor_ignore").getAsDouble() + mode.get("armor_ignore").getAsDouble() <= .35);
        assertTrue(extra.get("head_shot_multiplier").getAsDouble() + mode.get("head_shot_multiplier").getAsDouble() <= 1.5);
        assertEquals(75, copy.get("ammo_amount").getAsInt());
    }

    @Test void unknownGunsAndUnrelatedResourceTypesKeepTheirNativeStats() {
        var data = json("{\"bullet\":{\"damage\":100},\"aim_time\":0.1}");
        assertSame(data, gun("other:experimental", data));
        assertSame(data, gun("tacz:ak47_data", data));
        var input = Map.<String, JsonElement>of(id("tacz:m95_data"), data);
        assertSame(input, TaczWeaponBalance.apply("GUN_INDEX", input));
    }

    @Test void attachmentReplacementRemovesOldLuaAndKeepsMagazineAndCosmetics() {
        var original = json("""
                {"armor_ignore":{"function":"y = x * 4","addend":1},"damage":{"multiplier":1.3},
                "extended_mag_level":3,"weight":0.6}
                """);
        var copy = TaczWeaponBalance.apply("ATTACHMENT_DATA", Map.of(id("tacz:ammo_mod_fmj_data"), original))
                .get(id("tacz:ammo_mod_fmj_data")).getAsJsonObject();
        assertFalse(copy.getAsJsonObject("armor_ignore").has("addend"));
        assertTrue(copy.getAsJsonObject("armor_ignore").get("function").getAsString().contains("0.55"));
        assertEquals(.9, copy.getAsJsonObject("damage").get("multiplier").getAsDouble());
        assertEquals(3, copy.get("extended_mag_level").getAsInt());
        assertEquals(.6, copy.get("weight").getAsDouble());
        assertTrue(original.getAsJsonObject("armor_ignore").has("addend"));
    }

    @Test void exclusiveAmmoOverridesArePatchedEvenOnOtherwiseUntouchedGuns() {
        var data = json("""
                {"bullet":{"damage":9},"exclusive_attachments":{
                "tacz:ammo_mod_hp":{"damage":{"multiplier":2},"head_shot":{"multiplier":4}},
                "other:optic":{"damage":{"addend":1}}}}
                """);
        var copy = gun("tacz:ak47_data", data);
        var exclusive = copy.getAsJsonObject("exclusive_attachments");
        assertEquals(1.15, exclusive.getAsJsonObject("tacz:ammo_mod_hp").getAsJsonObject("damage").get("multiplier").getAsDouble());
        assertEquals(.9, exclusive.getAsJsonObject("tacz:ammo_mod_hp").getAsJsonObject("head_shot").get("multiplier").getAsDouble());
        assertEquals(data.getAsJsonObject("bullet"), copy.getAsJsonObject("bullet"));
        assertEquals(data.getAsJsonObject("exclusive_attachments").get("other:optic"), exclusive.get("other:optic"));
    }

    @Test void retiredPacksDoNotReceiveWeaponOrAttachmentRules() {
        for (String namespace : new String[]{"fmic", "ccrp", "classicr", "cib", "cibs"}) {
            var data = json("{\"bullet\":{\"damage\":85},\"damage\":{\"multiplier\":4}}");
            for (String resource : new String[]{"ch_sr_data", "mrad_data", "ammo_mod_hap_data", "hac_ap_data", "type73_data", "cs_awp_data", "qbu202_lingche_data"}) {
                String key = namespace + ":" + resource;
                assertSame(data, gun(key, data));
                assertSame(data, TaczWeaponBalance.apply("ATTACHMENT_DATA", Map.of(key, data)).get(key));
            }
        }
    }

    @Test void movementSeparatesMachineGunsAndHeavySemiautomaticRiflesWithoutChangingWeight() {
        var data = json("""
                {"rpm":650,"weight":8,"bullet":{"damage":8},
                "movement_speed":{"base":0,"aim":-0.25,"reload":-0.2}}
                """);
        var lmg = gun("tacz:m249_data", data);
        var speed = lmg.getAsJsonObject("movement_speed");
        assertEquals(-.15, speed.get("base").getAsDouble());
        assertEquals(-.60, speed.get("aim").getAsDouble());
        assertEquals(-.40, speed.get("reload").getAsDouble());
        assertEquals(8, lmg.get("weight").getAsDouble());
        var heavy = gun("tacz:m107_data", data).getAsJsonObject("movement_speed");
        assertEquals(-.30, heavy.get("base").getAsDouble());
        assertEquals(-.75, heavy.get("aim").getAsDouble());
        var dmr = gun("tacz:mk14_data", data).getAsJsonObject("movement_speed");
        assertEquals(-.10, dmr.get("base").getAsDouble());
        assertEquals(-.45, dmr.get("aim").getAsDouble());
        assertEquals(data.get("movement_speed"), gun("tacz:ak47_data", data).get("movement_speed"));
        assertEquals(data.get("movement_speed"), gun("tacz:deagle_data", data).get("movement_speed"));
        assertEquals(lmg, gun("tacz:m249_data", lmg));
    }
    @Test void scarHandlingNerfIsIsolatedAndDoesNotCompound() {
        var source=json("""
                {"rpm":570,"weight":4.6,"aim_time":0.24,"bullet":{"damage":14,
                "extra_damage":{"armor_ignore":0.5,"head_shot_multiplier":1.5}},
                "recoil":{"pitch":[{"time":0,"value":[1,1]}]},"ammo_amount":20}
                """);
        var scar=gun("tacz:scar_h_data",source);
        assertEquals(.30,scar.get("aim_time").getAsDouble());
        assertEquals(-.35,scar.getAsJsonObject("movement_speed").get("aim").getAsDouble());
        assertEquals(1.3,scar.getAsJsonObject("recoil").getAsJsonArray("pitch").get(0).getAsJsonObject().getAsJsonArray("value").get(0).getAsDouble());
        assertEquals(105.0/9.5,scar.getAsJsonObject("bullet").get("damage").getAsDouble(),1e-6);
        assertEquals(20,scar.get("ammo_amount").getAsInt());
        assertEquals(scar,gun("tacz:scar_h_data",scar));
        assertEquals(.24,source.get("aim_time").getAsDouble());
        assertEquals(source.get("recoil"),gun("tacz:hcar_data",source).get("recoil"));
        assertEquals(570,scar.get("rpm").getAsInt());
    }
    @Test void antiMaterielIsHeavierThanDmrAndStandardBoltAction() {
        var source=json("{\"rpm\":60,\"bullet\":{\"damage\":20}}");
        var anti=gun("tacz:m95_data",source).getAsJsonObject("movement_speed");
        var bolt=gun("tacz:m700_data",source).getAsJsonObject("movement_speed");
        var dmr=gun("tacz:mk14_data",source).getAsJsonObject("movement_speed");
        assertEquals(-.8,anti.get("aim").getAsDouble());
        for(String key:java.util.List.of("base","aim","reload")){
            assertTrue(anti.get(key).getAsDouble()<bolt.get(key).getAsDouble());
            assertTrue(anti.get(key).getAsDouble()<dmr.get(key).getAsDouble());
        }
    }
}
