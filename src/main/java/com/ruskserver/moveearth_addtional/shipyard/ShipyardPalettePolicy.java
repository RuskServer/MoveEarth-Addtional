package com.ruskserver.moveearth_addtional.shipyard;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The mod allow-list and block deny-list are independent from optional price overrides. */
public record ShipyardPalettePolicy(Set<String> allowedMods,Map<String,String> blockedBlocks,
                                   Map<String,ShipyardPrice.Grade> priceOverrides) {
    public static final ShipyardPalettePolicy CURRENT=load();
    public ShipyardPalettePolicy {
        allowedMods=Collections.unmodifiableSet(new LinkedHashSet<>(allowedMods));
        blockedBlocks=Map.copyOf(blockedBlocks);priceOverrides=Map.copyOf(priceOverrides);
    }
    public boolean allows(String id) {
        int colon=id.indexOf(':');
        return colon>0 && allowedMods.contains(id.substring(0,colon)) && !blockedBlocks.containsKey(id);
    }
    private static ShipyardPalettePolicy load() {
        try(var stream=Objects.requireNonNull(ShipyardPalettePolicy.class.getResourceAsStream(
                "/data/moveearth_addtional/shipyard/palette.json"));var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) {
            var root=JsonParser.parseReader(reader).getAsJsonObject();
            Set<String> mods=new LinkedHashSet<>();Map<String,String> blocked=new HashMap<>();Map<String,ShipyardPrice.Grade> prices=new HashMap<>();
            root.getAsJsonArray("allowedMods").forEach(e->mods.add(e.getAsString()));
            root.getAsJsonObject("blockedBlocks").entrySet().forEach(e->blocked.put(e.getKey(),e.getValue().getAsString()));
            root.getAsJsonObject("priceOverrides").entrySet().forEach(e->prices.put(e.getKey(),ShipyardPrice.Grade.valueOf(e.getValue().getAsString())));
            return new ShipyardPalettePolicy(mods,blocked,prices);
        }catch(java.io.IOException e){throw new IllegalStateException("Cannot load shipyard palette policy",e);}
    }
}
