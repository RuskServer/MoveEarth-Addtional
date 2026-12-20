package com.ruskserver.lunar.ship;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class ShipGun {
    static final int MIN_DISTANCE = 2;
    public static final int MAX_DISTANCE = 48;
    static final int SCROLL_STEP = 2;
    static final int MAX_SPEED = 72;

    // Keep recognizing items created by older builds.
    private static final String MARKER = "moveearth_deck_gun";

    static ItemStack create() {
        ItemStack gun = new ItemStack(Items.BLAZE_ROD);
        gun.set(DataComponents.CUSTOM_NAME, Component.translatableWithFallback("lunar.gun.name", "Lunar Gravity Gun"));
        CustomData.update(DataComponents.CUSTOM_DATA, gun, tag -> tag.putBoolean(MARKER, true));
        return gun;
    }

    public static boolean isGun(ItemStack stack) {
        return stack.is(Items.BLAZE_ROD)
            && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(MARKER);
    }
}
