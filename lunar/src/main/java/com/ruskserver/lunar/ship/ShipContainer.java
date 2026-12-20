package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.api.LunarStorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

record ShipContainer(ServerLevel outside, ShipyardCircuit circuit, BlockPos position, Container storage)
    implements LunarStorageView {
    @Override public int getContainerSize() { return storage.getContainerSize(); }
    @Override public boolean isEmpty() { return storage.isEmpty(); }
    @Override public ItemStack getItem(int slot) { return storage.getItem(slot); }
    @Override public ItemStack removeItem(int slot, int count) { return storage.removeItem(slot, count); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return storage.removeItemNoUpdate(slot); }
    @Override public void setItem(int slot, ItemStack stack) { storage.setItem(slot, stack); }
    @Override public int getMaxStackSize() { return storage.getMaxStackSize(); }
    @Override public void setChanged() { storage.setChanged(); }
    @Override public void clearContent() { storage.clearContent(); }

    @Override
    public boolean stillValid(Player player) {
        return player.level() == outside && player.isAlive() && circuit.container(position) == storage
            && ShipServer.canUseContainer(player, outside, circuit, position);
    }
}
