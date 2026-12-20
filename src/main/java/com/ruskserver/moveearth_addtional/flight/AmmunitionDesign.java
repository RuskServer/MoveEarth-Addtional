package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public record AmmunitionDesign(int caliber, int casing, Kind kind, Tracer tracer) {
    private static final String KEY = "AmmunitionDesign";
    public static final AmmunitionDesign DEFAULT = new AmmunitionDesign(CannonDesign.DEFAULT.caliber(),
            CannonDesign.DEFAULT.casing(), Kind.STANDARD, Tracer.OFF);

    public enum Kind {
        STANDARD("standard"), PIERCING("piercing"), BURST("burst");

        public final String key;

        Kind(String key) { this.key = key; }
    }

    public enum Tracer {
        OFF("off"), AMBER("amber"), CYAN("cyan");

        public final String key;

        Tracer(String key) { this.key = key; }
    }

    public AmmunitionDesign {
        if (!CannonDesign.validCartridge(caliber, casing) || kind == null || tracer == null)
            throw new IllegalArgumentException("Invalid ammunition design");
    }

    static AmmunitionDesign decode(int caliber, int casing, int kind, int tracer) {
        return CannonDesign.validCartridge(caliber, casing) && kind >= 0 && kind < Kind.values().length
                && tracer >= 0 && tracer < Tracer.values().length
                ? new AmmunitionDesign(caliber, casing, Kind.values()[kind], Tracer.values()[tracer]) : null;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putIntArray("Settings", new int[]{caliber, casing, kind.ordinal(), tracer.ordinal()});
        return tag;
    }

    static AmmunitionDesign read(CompoundTag tag) {
        int[] values = tag.getIntArray("Settings");
        return values.length == 4 ? decode(values[0], values[1], values[2], values[3]) : null;
    }

    public static AmmunitionDesign fromBlueprint(ItemStack stack) {
        if (!stack.is(ModItems.AMMUNITION_BLUEPRINT.get())) return null;
        return readFrom(stack);
    }

    static Kind kindOf(AmmunitionDesign profile) {
        // Legacy stacks have only CannonAmmo, without a design compound.
        return profile == null ? Kind.STANDARD : profile.kind();
    }

    public static AmmunitionDesign fromRounds(ItemStack stack) {
        return stack.is(ModItems.CHAIN_GUN_ROUND.get()) ? readFrom(stack) : null;
    }

    private static AmmunitionDesign readFrom(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : read(data.copyTag().getCompound(KEY));
    }

    public ItemStack blueprint() {
        var stack = new ItemStack(ModItems.AMMUNITION_BLUEPRINT.get());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, save()));
        stack.set(DataComponents.CUSTOM_NAME, text("blueprint_name", caliber, casing));
        return stack;
    }

    public ItemStack rounds(int count) {
        var stack = new ItemStack(ModItems.CHAIN_GUN_ROUND.get(), count);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.put(KEY, save());
            tag.putInt("CannonAmmo", caliber * 4096 + casing);
        });
        stack.set(DataComponents.CUSTOM_NAME, text("round_name", caliber, casing, text("kind." + kind.key)));
        return stack;
    }

    public static Component text(String key, Object... args) {
        return Component.translatable("ammunition.moveearth_addtional." + key, args);
    }
}
