package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Each block owns its own rounds. Forming/splitting changes the view, never the stacks. */
public final class AmmoStore extends BlockEntity {
    boolean detonating;
    private static final int MAX_CELLS = 64;
    static final int RACKS = 9;
    final SimpleContainer racks = new SimpleContainer(RACKS) {
        @Override public boolean canPlaceItem(int index, ItemStack stack) { if (caliber(stack) == 0) return false;
            var cells = group();
            return fits(cells, cells.indexOf(AmmoStore.this), index, stack); }
    };

    public net.neoforged.neoforge.items.IItemHandler automation() {
        return ready ? null : new net.neoforged.neoforge.items.wrapper.InvWrapper(racks);
    }
    final boolean ready;
    final ReadyStock arenaStock = new ReadyStock();

    public AmmoStore(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AMMO_STORE.get(), pos, state);
        ready = ((AmmoStoreBlock) state.getBlock()).ready;
        racks.addListener(ignored -> setChanged());
    }

    static int caliber(ItemStack stack) {
        if (!stack.is(com.ruskserver.moveearth_addtional.item.ModItems.CHAIN_GUN_ROUND.get())) return 0;
        int key = CannonDesign.ammoKey(stack);
        int bore = key / 4096, casing = key % 4096;
        if (!CannonDesign.validCartridge(bore, casing)) return 0;
        var profile = AmmunitionDesign.fromRounds(stack);
        return profile == null || profile.caliber() == bore && profile.casing() == casing ? bore : 0;
    }

    static AmmoStore at(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof AmmoStore store && !store.isRemoved() ? store : null;
    }

    // Keep damaged racks connected by their remaining faces. Bound the search even in oversized builds.
    List<AmmoStore> group() {
        var cells = new LinkedHashSet<AmmoStore>();
        var queue = new ArrayDeque<AmmoStore>();
        cells.add(this);
        queue.add(this);
        while (!queue.isEmpty()) {
            var current = queue.removeFirst();
            for (var d : Direction.values()) {
                var p = current.worldPosition.relative(d);
                if (!level.hasChunkAt(p) || !level.getBlockState(p).is(getBlockState().getBlock())) continue;
                var other = at(level, p);
                if (other == null || !cells.add(other)) continue;
                if (cells.size() > MAX_CELLS) return List.of(this);
                queue.add(other);
            }
        }
        return cells.stream().sorted(Comparator.comparing(AmmoStore::getBlockPos)).toList();
    }

    static ItemStack take(List<AmmoStore> stores, Predicate<ItemStack> accepts) {
        for (var store : stores) for (int i = 0; i < RACKS; i++) {
            var stack = store.racks.getItem(i);
            if (!stack.isEmpty() && accepts.test(stack)) return store.racks.removeItem(i, 1);
        }
        return ItemStack.EMPTY;
    }

    private static boolean fits(List<AmmoStore> cells, int row, int slot, ItemStack stack) {
        if (row < 0) return false;
        int start = row / 3 * 3;
        return BulkInventory.fitsRack(row % 3 * RACKS + slot, Math.min(3, cells.size() - start), stack,
                i -> cells.get(start + i / RACKS).racks.getItem(i % RACKS));
    }

    boolean putOne(ItemStack round) {
        if (caliber(round) == 0) return false;
        var cells = group();
        for (int pass = 0; pass < 2; pass++) {
            for (int row = 0; row < cells.size(); row++) {
                var rack = cells.get(row).racks;
                for (int slot = 0; slot < RACKS; slot++) {
                    var old = rack.getItem(slot);
                    if (old.isEmpty() != (pass == 1)) continue;
                    if (!old.isEmpty() && (!ItemStack.isSameItemSameComponents(old, round)
                            || old.getCount() >= rack.getMaxStackSize(old))) continue;
                    if (!fits(cells, row, slot, round)) continue;
                    rack.setItem(slot, round.copyWithCount(old.getCount() + 1));
                    return true;
                }
            }
        }
        return false;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        net.minecraft.world.ContainerHelper.saveAllItems(tag, racks.getItems(), registries);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        racks.getItems().clear();
        net.minecraft.world.ContainerHelper.loadAllItems(tag, racks.getItems(), registries);
    }
}
