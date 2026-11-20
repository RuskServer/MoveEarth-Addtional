package com.ruskserver.moveearth_addtional.compat.tacz;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Server resource-load policy. The modified JSON also becomes TaCZ's native network cache. */
public final class TaczWeaponBalance {
    private static final JsonObject RULES = loadRules();

    private TaczWeaponBalance() { }

    private static JsonObject loadRules() {
        String path = "/assets/moveearth_addtional/balance/tacz_weapon_balance.json";
        try (var stream = TaczWeaponBalance.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing " + path);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot load TaCZ balance rules", e);
        }
    }

    /** Copy-on-write: neither shared preparation results nor third-party pack files are mutated. */
    public static <K> Map<K, JsonElement> apply(String type, Map<K, JsonElement> input) {
        if (!type.equals("GUN_DATA") && !type.equals("ATTACHMENT_DATA")) return input;
        JsonObject targets = RULES.getAsJsonObject(type.equals("GUN_DATA") ? "guns" : "attachments");
        Map<K, JsonElement> result = new LinkedHashMap<>(input);
        input.forEach((id, element) -> {
            if (!element.isJsonObject()) return;
            if (!targets.has(id.toString()) && (type.equals("ATTACHMENT_DATA")
                    || object(element.getAsJsonObject(), "exclusive_attachments") == null)) return;
            JsonObject copy = element.getAsJsonObject().deepCopy();
            if (type.equals("GUN_DATA")) {
                if (targets.has(id.toString())) {
                    String profile = targets.get(id.toString()).getAsString();
                    balanceGun(copy, RULES.getAsJsonObject("profiles").getAsJsonObject(profile));
                    JsonObject overrides = RULES.getAsJsonObject("movement_overrides");
                    if (overrides != null && overrides.has(id.toString())) {
                        copy.add("movement_speed", overrides.get(id.toString()).deepCopy());
                    }
                }
                // Gun-exclusive values override the global attachment definition in TaCZ.
                JsonObject exclusive = object(copy, "exclusive_attachments");
                if (exclusive != null) exclusive.entrySet().forEach(entry -> {
                    if (entry.getValue().isJsonObject()) patchAttachment(entry.getKey(), entry.getValue().getAsJsonObject());
                });
            } else {
                replaceProperties(copy, targets.getAsJsonObject(id.toString()));
            }
            result.put(id, copy);
        });
        return result;
    }

    private static void patchAttachment(String attachmentId, JsonObject data) {
        JsonObject patches = RULES.getAsJsonObject("attachment_ids");
        if (patches.has(attachmentId)) replaceProperties(data, patches.getAsJsonObject(attachmentId));
    }

    /** Modifier objects are replaced as a whole: an old Lua function must not survive a new multiplier. */
    private static void replaceProperties(JsonObject target, JsonObject patch) {
        patch.entrySet().forEach(entry -> target.add(entry.getKey(), entry.getValue().deepCopy()));
    }

    private static void balanceGun(JsonObject gun, JsonObject limits) {
        JsonObject bullet = object(gun, "bullet");
        if (bullet == null) return;
        JsonObject extra = object(bullet, "extra_damage");
        if (extra == null) { extra = new JsonObject(); bullet.add("extra_damage", extra); }
        double originalPeak = number(bullet, "damage", 0);
        if (extra.has("damage_adjust") && extra.get("damage_adjust").isJsonArray()) {
            for (var point : extra.getAsJsonArray("damage_adjust")) {
                if (point.isJsonObject()) originalPeak = Math.max(originalPeak, number(point.getAsJsonObject(), "damage", 0));
            }
        }
        double rpm = number(gun, "rpm", 1);
        double cap = damageCap(limits, rpm);
        double scale = originalPeak > 0 ? Math.min(1, cap / originalPeak) : 1;
        scaleDamage(bullet, scale);
        if (extra.has("damage_adjust") && extra.get("damage_adjust").isJsonArray()) {
            for (var point : extra.getAsJsonArray("damage_adjust")) if (point.isJsonObject()) scaleDamage(point.getAsJsonObject(), scale);
        }
        cap(extra, "armor_ignore", number(limits, "armor_ignore", 1), 0);
        cap(extra, "head_shot_multiplier", number(limits, "headshot", 2), 1.5);
        gun.addProperty("aim_time", Math.max(number(gun, "aim_time", 0.2), number(limits, "aim_time", 0)));
        if (limits.has("movement_speed")) gun.add("movement_speed", limits.get("movement_speed").deepCopy());

        // Explicit curves are absolute, so resource reloads never compound recoil multipliers.
        if (limits.has("recoil")) gun.add("recoil", limits.get("recoil").deepCopy());

        // Mode-specific deltas are applied after base stats by TaCZ. Keep their tradeoffs within the same budget.
        JsonObject modes = object(gun, "fire_mode_adjust");
        if (modes != null) for (var entry : modes.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject mode = entry.getValue().getAsJsonObject();
            double peak = originalPeak * scale;
            double modeCap = damageCap(limits, Math.max(1, rpm + number(mode, "rpm", 0)));
            double delta = number(mode, "damage", 0) * scale;
            mode.addProperty("damage", Math.max(-peak, Math.min(delta, modeCap - peak)));
            capDelta(mode, extra, "armor_ignore", number(limits, "armor_ignore", 1), 0);
            capDelta(mode, extra, "head_shot_multiplier", number(limits, "headshot", 2), 1.5);
        }
    }

    private static void capDelta(JsonObject mode, JsonObject base, String key, double max, double fallback) {
        double value = number(base, key, fallback);
        if (mode.has(key)) mode.addProperty(key, Math.max(-value, Math.min(number(mode, key, 0), max - value)));
    }

    private static double damageCap(JsonObject limits, double rpm) {
        return Math.min(number(limits, "damage", Double.MAX_VALUE),
                number(limits, "raw_dps", Double.MAX_VALUE) * 60 / Math.max(1, rpm));
    }

    private static void cap(JsonObject object, String key, double max, double fallback) {
        object.addProperty(key, Math.max(0, Math.min(number(object, key, fallback), max)));
    }

    private static void scaleDamage(JsonObject object, double scale) {
        if (object.has("damage")) object.addProperty("damage", number(object, "damage", 0) * scale);
    }

    private static JsonObject object(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : null;
    }

    private static double number(JsonObject object, String key, double fallback) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive() || !object.getAsJsonPrimitive(key).isNumber()) return fallback;
        double value = object.get(key).getAsDouble();
        return Double.isFinite(value) ? value : fallback;
    }
}
