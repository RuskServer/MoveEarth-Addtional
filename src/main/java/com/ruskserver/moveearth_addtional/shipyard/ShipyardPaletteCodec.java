package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings.Rule;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.Map;

/** Shared NBT format for the world's palette journal and client snapshots. */
public final class ShipyardPaletteCodec {
    private ShipyardPaletteCodec() { }

    public static CompoundTag encode(ShipyardPaletteSettings settings) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Revision", settings.revision());
        tag.put("Mods", encodeRules(settings.mods()));
        tag.put("Blocks", encodeRules(settings.blocks()));
        return tag;
    }

    public static ShipyardPaletteSettings decode(CompoundTag tag) {
        return new ShipyardPaletteSettings(tag.getLong("Revision"),
                decodeRules(tag.getCompound("Mods")), decodeRules(tag.getCompound("Blocks")));
    }

    private static CompoundTag encodeRules(Map<String, Rule> rules) {
        CompoundTag tag = new CompoundTag();
        rules.forEach((key, rule) -> tag.putByte(key, (byte) rule.ordinal()));
        return tag;
    }

    private static Map<String, Rule> decodeRules(CompoundTag tag) {
        Map<String, Rule> rules = new HashMap<>();
        for (String key : tag.getAllKeys()) {
            int value = tag.getByte(key);
            if (tag.contains(key, Tag.TAG_BYTE) && value >= Rule.ALLOW.ordinal() && value <= Rule.DENY.ordinal()) {
                rules.put(key, Rule.values()[value]);
            }
        }
        return rules;
    }
}
