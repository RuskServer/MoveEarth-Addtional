package com.ruskserver.moveearth_addtional.pvp.reward;

import net.minecraft.world.item.ItemStack;

/** Rewards purchased with PvP challenge points. */
public enum PvpExchange {
    BLAZE_RODS(150, "ブレイズロッド ×4");

    private final int cost;
    private final String displayName;

    PvpExchange(int cost, String displayName) {
        this.cost = cost;
        this.displayName = displayName;
    }

    public int cost() {
        return cost;
    }

    public String displayName() {
        return displayName;
    }

    public ItemStack stack() {
        return switch (this) {
            case BLAZE_RODS -> new ItemStack(net.minecraft.world.item.Items.BLAZE_ROD, 4);
        };
    }

    public static PvpExchange byOrdinal(int ordinal) {
        PvpExchange[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }
}
