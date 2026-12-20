package com.ruskserver.moveearth_addtional.vault;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.DataSlot;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class VaultMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(
            net.minecraft.core.registries.Registries.MENU, "moveearth_addtional");
    public static final java.util.function.Supplier<MenuType<VaultMenu>> TYPE = TYPES.register("subspace_vault",
            () -> new MenuType<>(VaultMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final int SLOT_COUNT = VaultLedger.SLOTS;
    private static final int MASK_BITS = 14;
    private final ServerPlayer owner;
    private final BlockPos access;
    private final int site;
    private final DataSlot remoteLow = DataSlot.standalone();
    private final DataSlot remoteHigh = DataSlot.standalone();
    private final DataSlot usage = DataSlot.standalone();
    private final DataSlot locked = DataSlot.standalone();

    public static void register(net.neoforged.bus.api.IEventBus bus) { TYPES.register(bus); }

    private VaultMenu(int id, Inventory inventory) {
        this(id, inventory, null, BlockPos.ZERO, -1, new SimpleContainer(SLOT_COUNT));
    }

    VaultMenu(int id, Inventory inventory, ServerPlayer owner, BlockPos access, int site) {
        this(id,inventory,owner,access,site,locker(owner,access,site));
    }

    private VaultMenu(int id, Inventory inventory, ServerPlayer owner, BlockPos access, int site, Container locker) {
        super(TYPE.get(), id);
        this.owner = owner;
        this.access = access.immutable();
        this.site = site;
        addDataSlot(remoteLow);
        addDataSlot(remoteHigh);
        addDataSlot(usage);
        addDataSlot(locked);
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) {
            int slot = row*9+column;
            addSlot(new Slot(locker,slot,8+column*18,18+row*18) {
                @Override public boolean mayPlace(ItemStack item) { return owner == null ? !remoteOccupied(slot) && !depositLocked() : locker.canPlaceItem(slot,item); }
            });
        }
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory,9+row*9+column,8+column*18,105+row*18));
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory,column,8+column*18,163));
        updateStatus();
    }

    private static Container locker(ServerPlayer owner, BlockPos access, int site) {
        var ledger = VaultLedger.get(owner.server);
        var idKey = owner.getUUID();
        return new SimpleContainer(VaultLedger.SLOTS) {
            @Override public ItemStack getItem(int slot) {
                var value = ledger.entry(idKey,slot);
                return value != null && value.site() == site ? value.item() : ItemStack.EMPTY;
            }

            @Override public void setItem(int slot, ItemStack stack) {
                var previous = ledger.entry(idKey,slot);
                if (previous != null && previous.site() != site && !previous.item().isEmpty()) return;
                ledger.set(idKey,slot,stack.isEmpty() ? null : new VaultLedger.Entry(site,stack));
            }

            @Override public ItemStack removeItem(int slot, int count) {
                ItemStack stack = getItem(slot).split(count);
                if (!stack.isEmpty()) setItem(slot,getItem(slot));
                return stack;
            }

            @Override public ItemStack removeItemNoUpdate(int slot) {
                ItemStack stack = getItem(slot);
                if (!stack.isEmpty()) setItem(slot,ItemStack.EMPTY);
                return stack;
            }

            @Override public void setChanged() { ledger.setDirty(); }

            @Override public boolean canPlaceItem(int slot, ItemStack item) {
                var previous = ledger.entry(idKey,slot);
                if (previous != null && !previous.item().isEmpty() && previous.site() != site) return false;
                return VaultService.canAccess(owner, access, site) && !VaultService.depositLocked(owner);
            }
        };
    }

    public boolean remoteOccupied(int slot) {
        return slot >= 0 && slot < SLOT_COUNT
                && (((remoteHigh.get() << MASK_BITS) | remoteLow.get()) & (1 << slot)) != 0;
    }

    public int usedSlots() { return usage.get(); }
    public boolean depositLocked() { return locked.get() != 0; }

    @Override public boolean stillValid(Player player) {
        return owner == null || player == owner && VaultService.canAccess(owner, access, site);
    }

    @Override public void broadcastChanges() {
        updateStatus();
        super.broadcastChanges();
    }

    private void updateStatus() {
        if (owner == null) return;
        var ledger = VaultLedger.get(owner.server);
        int occupied = 0, remote = 0;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            var entry = ledger.entry(owner.getUUID(),slot);
            if (entry == null || entry.item().isEmpty()) continue;
            occupied++;
            if (entry.site() != site) remote |= 1 << slot;
        }
        usage.set(occupied);
        remoteLow.set(remote & ((1 << MASK_BITS)-1));
        remoteHigh.set(remote >>> MASK_BITS);
        locked.set(VaultService.depositLocked(owner) ? 1 : 0);
    }

    @Override public ItemStack quickMoveStack(Player player,int index) {
        if (!stillValid(player) || (index >= SLOT_COUNT && (owner == null ? depositLocked() : VaultService.depositLocked(owner)))) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem(), copy = source.copy();
        boolean moved = index < VaultLedger.SLOTS
                ? moveItemStackTo(source,VaultLedger.SLOTS,slots.size(),true)
                : moveItemStackTo(source,0,VaultLedger.SLOTS,false);
        if (!moved) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player,source);
        return copy;
    }
}
