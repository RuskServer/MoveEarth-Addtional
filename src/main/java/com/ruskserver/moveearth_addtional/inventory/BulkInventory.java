package com.ruskserver.moveearth_addtional.inventory;

import com.ruskserver.lunar.api.LunarStorageView;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.item.ModItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/** Footprints derived from actual stacks. Covered cells never contain dummy stacks or saved data. */
public final class BulkInventory {
    private static final int COLUMNS = 9;
    private static final int CHEST_HALF = 27;
    private static final Set<Container> CLIENT_CHESTS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    public static final Size SINGLE = new Size(1, 1);
    private static final Size VERTICAL = new Size(1, 2);
    private static final Size DOUBLE = new Size(2, 1);
    private static final Size TUBE = new Size(3, 1);

    public record Size(int width, int height) {}

    public record Footprint(int anchor, long cells) {}

    public record HotbarCannon(int anchor, int width) {
        public boolean covers(int slot) { return slot >= anchor && slot < anchor + width; }
    }

    private BulkInventory() {}

    public static Size size(ItemStack stack) {
        if (stack.isEmpty()) return SINGLE;
        if (stack.is(ModItems.SHIP_CHAIN_GUN.get())) {
            var design = CannonDesign.fromItem(stack);
            int length = (design == null ? CannonDesign.DEFAULT : design).barrel();
            int width = 2 + (length - CannonDesign.MIN_BARREL) * (COLUMNS - 2)
                    / (CannonDesign.MAX_BARREL - CannonDesign.MIN_BARREL);
            return new Size(width, 2);
        }
        if (stack.is(ModItems.BARREL_STEEL_TUBE.get())) return TUBE;
        if (stack.is(ModItems.BREECH_UNIT.get()) || stack.is(ModItems.REINFORCING_COLLAR.get())) return DOUBLE;
        if (stack.is(ModItems.CHAIN_GUN_ROUND.get())) {
            int key = CannonDesign.ammoKey(stack);
            return CannonDesign.validCartridge(key / 4096, key % 4096)
                    ? shellSize(key / 4096, key % 4096) : VERTICAL;
        }
        if (stack.is(ModItems.FORMED_SHELL_BLANK.get())
                || stack.is(ModItems.COMPRESSED_CHARGE.get())) return VERTICAL;
        return SINGLE;
    }

    public static void markClientChest(Container container) { CLIENT_CHESTS.add(container); }

    private static boolean isChest(Container container) {
        if (container instanceof LunarStorageView view) return isChest(view.storage());
        return container instanceof ChestBlockEntity || container instanceof BarrelBlockEntity
                || container instanceof ShulkerBoxBlockEntity || container instanceof MinecartChest
                || container instanceof CompoundContainer && container.getContainerSize() == 54
                || CLIENT_CHESTS.contains(container);
    }

    private static int region(Container container, int slot) {
        if (container instanceof Inventory) {
            return slot >= 0 && slot < Inventory.INVENTORY_SIZE ? 0 : -1;
        }
        return slot >= 0 && slot < container.getContainerSize() && isChest(container) ? slot / CHEST_HALF * CHEST_HALF : -1;
    }

    private static int cells(Container container) {
        return container instanceof Inventory ? Inventory.INVENTORY_SIZE : CHEST_HALF;
    }

    public static Size shellSize(int bore, int casing) {
        int width = Math.clamp(1 + Math.ceilDiv(4 * casing + 11 * bore, 1520), 2, 9);
        return new Size(width, bore < 150 ? 1 : bore < 350 ? 2 : 3);
    }

    public static boolean fitsRack(int index, int rows, ItemStack stack,
                                   java.util.function.IntFunction<ItemStack> contents) {
        int cells = rows * COLUMNS;
        long mask = rectangle(index, cells, size(stack));
        if (mask == 0) return false;
        for (int i = 0; i < cells; i++) {
            if (i == index) continue;
            var other = contents.apply(i);
            if (other.isEmpty()) continue;
            // Preserve even a legacy anchor which no longer fits its page.
            if ((mask & (rectangle(i, cells, size(other)) | (1L << i))) != 0) return false;
        }
        return true;
    }

    private static long rectangle(int local, int cells, Size size) {
        if (local < 0 || local >= cells) return 0;
        boolean hotbar = cells == Inventory.INVENTORY_SIZE && local < COLUMNS;
        if (hotbar && size == VERTICAL) size = DOUBLE;
        if (local % COLUMNS + size.width() > COLUMNS) return 0;
        long row = ((1L << size.width()) - 1) << local;
        if (size.height() == 1) return row;
        // Hotbar slots are stored first. Their visible neighbor is the last main-inventory row.
        if (hotbar) return size.height() == 2 ? row | (row << (Inventory.INVENTORY_SIZE - COLUMNS)) : 0;
        if (local / COLUMNS + size.height() > cells / COLUMNS) return 0;
        long mask = row;
        for (int i = 1; i < size.height(); i++) mask |= row << (i * COLUMNS);
        return mask;
    }

    private static long physical(Container container, int start, int cells, int firstExcluded, int secondExcluded) {
        long result = 0;
        for (int i = 0; i < cells; i++) {
            int index = start + i;
            if (index != firstExcluded && index != secondExcluded && !container.getItem(index).isEmpty()) result |= 1L << i;
        }
        return result;
    }

    private static long claimed(Container container, int start, int cells, long physical) {
        return claimed(container, start, cells, physical, null);
    }

    private static long claimed(Container container, int start, int cells, long physical, List<Footprint> spans) {
        long used = physical;
        for (long pending = physical; pending != 0; pending &= pending - 1) {
            int i = Long.numberOfTrailingZeros(pending);
            var size = size(container.getItem(start + i));
            if (size == SINGLE) continue;
            long extra = rectangle(i, cells, size) & ~(1L << i);
            // Conflicting legacy anchors remain available for extraction.
            if (extra != 0 && (used & extra) == 0) {
                used |= extra;
                if (spans != null) spans.add(new Footprint(start + i, (extra | (1L << i)) << start));
            }
        }
        return used;
    }

    public static boolean canPlace(Slot slot, ItemStack stack) {
        return canPlace(slot.container, slot.getContainerSlot(), stack);
    }

    public static boolean canPlace(Container container, int slot, ItemStack stack) {
        return canPlace(container, slot, stack, -1);
    }

    private static boolean canPlace(Container container, int slot, ItemStack stack, int alsoVacated) {
        if (stack.isEmpty()) return true;
        var footprint = size(stack);
        int start = region(container, slot);
        if (start == -1) return !(container instanceof Inventory) || footprint == SINGLE;
        int cells = cells(container);
        long footprintMask = rectangle(slot - start, cells, footprint);
        if (footprintMask == 0) return false;
        long present = physical(container, start, cells, slot, alsoVacated);
        return (claimed(container, start, cells, present) & footprintMask) == 0;
    }

    public static boolean canSwap(Container from, int source, Container to, int destination) {
        if (from == to && source == destination) return true;
        var outgoing = from.getItem(source);
        var incoming = to.getItem(destination);
        if (!canPlace(from, source, incoming, from == to ? destination : -1)
                || !canPlace(to, destination, outgoing, from == to ? source : -1)) return false;
        int start = region(from, source);
        if (from != to || start == -1 || region(to, destination) != start
                || incoming.isEmpty() || outgoing.isEmpty()) return true;
        int cells = cells(from);
        return (rectangle(source - start, cells, size(incoming))
                & rectangle(destination - start, cells, size(outgoing))) == 0;
    }

    public static int findEmpty(Inventory inventory, ItemStack stack) {
        var size = size(stack);
        int cells = cells(inventory);
        long used = claimed(inventory, 0, cells, physical(inventory, 0, cells, -1, -1));
        for (int i = 0; i < cells; i++) {
            long mask = rectangle(i, cells, size);
            if (mask != 0 && (used & mask) == 0) return i;
        }
        return -1;
    }

    public static boolean roomForStack(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) return true;
        int remaining = stack.getCount();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            var existing = inventory.getItem(i);
            if (ItemStack.isSameItemSameComponents(existing, stack) && canPlace(inventory, i, stack)) {
                remaining -= Math.max(0, inventory.getMaxStackSize(existing) - existing.getCount());
                if (remaining <= 0) return true;
            }
        }
        return remaining <= inventory.getMaxStackSize(stack) && findEmpty(inventory, stack) >= 0;
    }

    /** Actual multi-cell items, excluding compact placements left by older inventories. */
    public static List<Footprint> footprints(Container container) {
        if (!(container instanceof Inventory) && !isChest(container)) return List.of();
        var result = new ArrayList<Footprint>();
        int limit = container instanceof Inventory ? Inventory.INVENTORY_SIZE : container.getContainerSize();
        for (int start = 0; start < limit;) {
            int cells = cells(container);
            claimed(container, start, cells, physical(container, start, cells, -1, -1), result);
            start += cells;
        }
        return result;
    }

    public static List<HotbarCannon> hotbarCannons(Inventory inventory) {
        for (int slot = 0; slot < COLUMNS; slot++) {
            if (inventory.getItem(slot).is(ModItems.SHIP_CHAIN_GUN.get())) {
                long hotbar = (1L << COLUMNS) - 1;
                return footprints(inventory).stream()
                        .filter(footprint -> footprint.anchor() < COLUMNS
                                && inventory.getItem(footprint.anchor()).is(ModItems.SHIP_CHAIN_GUN.get()))
                        .map(footprint -> new HotbarCannon(footprint.anchor(), Long.bitCount(footprint.cells() & hotbar)))
                        .toList();
            }
        }
        return List.of();
    }

    public static int hotbarAnchor(Inventory inventory, int slot) {
        if (!Inventory.isHotbarSlot(slot) || !inventory.getItem(slot).isEmpty()) return slot;
        return anchorOf(hotbarCannons(inventory), slot);
    }

    public static int scrollHotbar(Inventory inventory, int direction) {
        int selected = Math.floorMod(inventory.selected, COLUMNS);
        var cannons = hotbarCannons(inventory);
        int current = anchorOf(cannons, selected);
        if (direction == 0) return current;
        for (int offset = 1; offset < COLUMNS; offset++) {
            int next = anchorOf(cannons, Math.floorMod(selected + direction * offset, COLUMNS));
            if (next != current) return next;
        }
        return current;
    }

    private static int anchorOf(List<HotbarCannon> cannons, int slot) {
        for (var cannon : cannons) if (cannon.covers(slot)) return cannon.anchor();
        return slot;
    }

    /** Covered slots for GUI rendering, indexed by backing container rather than GUI slot number. */
    public static long coveredSlots(Container container) {
        if (!(container instanceof Inventory) && !isChest(container)) return 0;
        int limit = container instanceof Inventory ? Inventory.INVENTORY_SIZE : container.getContainerSize();
        long result = 0;
        for (int start = 0; start < limit;) {
            int cells = cells(container);
            long present = physical(container, start, cells, -1, -1);
            result |= (claimed(container, start, cells, present) & ~present) << start;
            start += cells;
        }
        return result;
    }
}
