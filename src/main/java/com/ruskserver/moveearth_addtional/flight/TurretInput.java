package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/** Resolve the controller on each transfer. A cached belt endpoint can outlive a chunk or assembly. */
record TurretInput(ServerLevel world, BlockPos port, BlockPos root, BlockState expected) implements IItemHandler {
    private TurretDisplayEntity controller() {
        if (!world.hasChunkAt(root) || !world.hasChunkAt(port) || world.getBlockState(port) != expected
                || !world.getBlockState(root).is(expected.getBlock())) return null;
        var network = ConduitNetwork.of(world);
        if (!network.ownerAt(port).equals(network.ownerAt(root))) return null;
        return world.getBlockEntity(root) instanceof TurretDisplayEntity display && !display.isRemoved() ? display : null;
    }

    @Override public int getSlots() { return 1; }
    @Override public int getSlotLimit(int slot) { return slot == 0 ? 64 : 0; }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

    @Override public ItemStack getStackInSlot(int slot) {
        var entity = controller();
        return slot == 0 && entity != null ? entity.contents() : ItemStack.EMPTY;
    }

    @Override public boolean isItemValid(int slot, ItemStack stack) {
        var entity = controller();
        return slot == 0 && entity != null && entity.accepts(stack);
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        var entity = controller();
        if (slot != 0 || entity == null || !entity.accepts(stack)) return stack;
        int moved = entity.insert(stack, simulate, null);
        return moved == 0 ? stack : stack.copyWithCount(stack.getCount() - moved);
    }
}
