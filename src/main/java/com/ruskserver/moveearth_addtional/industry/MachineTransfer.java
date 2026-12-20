package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

final class MachineTransfer {
    private MachineTransfer() {}

    static boolean accepted(int offered, int remaining, boolean simulate) {
        return !simulate && remaining < offered;
    }

    static ItemStack afterInsert(BlockEntity machine, int offered, ItemStack remaining, boolean simulate) {
        if (accepted(offered, remaining.getCount(), simulate)) MachineTracking.automatedInput(machine);
        return remaining;
    }
}
