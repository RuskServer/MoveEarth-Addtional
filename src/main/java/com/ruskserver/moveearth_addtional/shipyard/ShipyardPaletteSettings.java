package com.ruskserver.moveearth_addtional.shipyard;

import java.util.HashMap;
import java.util.Map;

/** Per-world overrides. The bundled exclusions take precedence over every override. */
public record ShipyardPaletteSettings(long revision, Map<String, Rule> mods, Map<String, Rule> blocks) {
    public enum Scope { MOD, BLOCK }
    public enum Rule { DEFAULT, ALLOW, DENY }

    public static final int MAX_OVERRIDES = 1024;
    public static final ShipyardPaletteSettings DEFAULT = new ShipyardPaletteSettings(0, Map.of(), Map.of());
    public static final String VEHICLE_CORE = "moveearth_addtional:vehicle_core";

    public ShipyardPaletteSettings {
        mods = Map.copyOf(mods);
        blocks = Map.copyOf(blocks);
        if (revision < 0 || mods.size() + blocks.size() > MAX_OVERRIDES) {
            throw new IllegalArgumentException("Invalid shipyard palette settings");
        }
    }

    public Rule rule(Scope scope, String key) {
        return (scope == Scope.MOD ? mods : blocks).getOrDefault(key, Rule.DEFAULT);
    }

    private static boolean removedMod(String namespace) {
        return switch (namespace) {
            case "create", "createbigcannons", "aeronautics", "simulated", "sable", "loconautics", "create_warnautics",
                 "createdieselgenerators", "create_rns", "copycats", "createdeco", "dndecor" -> true;
            default -> false;
        };
    }

    public boolean allowsMod(String namespace) {
        if (removedMod(namespace)) return false;
        return switch (rule(Scope.MOD, namespace)) {
            case ALLOW -> true;
            case DENY -> false;
            case DEFAULT -> ShipyardPalettePolicy.CURRENT.allowedMods().contains(namespace);
        };
    }

    public boolean allows(String id) {
        int colon = id.indexOf(':');
        if (colon <= 0 || removedMod(id.substring(0, colon)) || isBlocked(id)) return false;
        if (VEHICLE_CORE.equals(id)) return true;
        return switch (rule(Scope.BLOCK, id)) {
            case ALLOW -> true;
            case DENY -> false;
            case DEFAULT -> allowsMod(id.substring(0, colon));
        };
    }

    public static boolean isBlocked(String id) {
        return ShipyardPalettePolicy.CURRENT.blockedBlocks().containsKey(id);
    }

    public ShipyardPaletteSettings change(Scope scope, String key, Rule rule) {
        if (rule(scope, key) == rule) return this;
        Map<String, Rule> edited = new HashMap<>(scope == Scope.MOD ? mods : blocks);
        if (rule == Rule.DEFAULT) edited.remove(key);
        else edited.put(key, rule);
        return new ShipyardPaletteSettings(Math.addExact(revision, 1),
                scope == Scope.MOD ? edited : mods, scope == Scope.BLOCK ? edited : blocks);
    }

}
