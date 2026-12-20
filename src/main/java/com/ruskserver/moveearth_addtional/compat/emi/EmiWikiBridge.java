package com.ruskserver.moveearth_addtional.compat.emi;

import dev.emi.emi.api.EmiApi;
import net.minecraft.world.item.ItemStack;

/** Called by the wiki key only when EMI is installed. */
public final class EmiWikiBridge {
    private EmiWikiBridge() {}

    public static boolean typing() {
        return EmiApi.isSearchFocused();
    }

    public static ItemStack hoveredItem() {
        var stacks = EmiApi.getHoveredStack(false).getStack().getEmiStacks();
        return stacks.size() == 1 ? stacks.getFirst().getItemStack() : ItemStack.EMPTY;
    }
}
