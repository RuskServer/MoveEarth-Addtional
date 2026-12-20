package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class OrdnanceMenu extends MachineMenu {
    public static final int SLOT_Y = 42;
    public static final int STOCK_X = 31, STOCK_Y = 95, STOCK_ROW_HEIGHT = 18;
    public static final int INVENTORY_TOP = 156;
    private final OrdnanceEntity machine;
    private final ContainerData data;

    OrdnanceMenu(int id, Inventory inventory) { this(id, inventory, null); }

    OrdnanceMenu(int id, Inventory playerInventory, OrdnanceEntity machine) {
        super(SteamOrdnance.MENU.get(), id, machine, 1);
        this.machine = machine;
        var inventory = machine == null ? new SimpleContainer(OrdnanceEntity.SLOTS) : machine.inventory();
        data = machine == null ? new SimpleContainerData(OrdnanceEntity.DATA_COUNT) : new ContainerData() {
            @Override public int get(int index) { return machine.data(index); }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return OrdnanceEntity.DATA_COUNT; }
        };
        for (int i = 0; i < OrdnanceEntity.SLOTS; i++) {
            int slot = i;
            boolean stock = stockSlot(slot);
            int x = stock ? STOCK_X : slot == OrdnanceEntity.OUTPUT ? 167 : 67;
            int y = stock ? STOCK_Y + OrdnanceEntity.portForSlot(slot) * STOCK_ROW_HEIGHT : SLOT_Y;
            addSlot(new Slot(inventory, slot, x, y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return slot == OrdnanceEntity.BLUEPRINT && OrdnanceEntity.acceptsBlueprint(forge(), stack);
                }
                @Override public boolean mayPickup(Player player) {
                    if (stock) return legacyStock(OrdnanceEntity.portForSlot(slot));
                    return slot != OrdnanceEntity.OUTPUT || BulkInventory.roomForStack(player.getInventory(), getItem());
                }
                @Override public boolean isActive() { return slot != OrdnanceEntity.THIRD_MATERIAL || forge(); }
            });
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInventory, 9+row*9+col, 26+18*col, INVENTORY_TOP+18*row));
        for (int col = 0; col < 9; col++) addSlot(new Slot(playerInventory, col, 26+18*col, INVENTORY_TOP+58));
        addDataSlots(data);
    }

    public boolean forge() { return data.get(0) == 1; }
    public int value(int index) { return data.get(index); }
    public Component assemblyHint() {
        int code = data.get(OrdnanceEntity.ASSEMBLY_CODE) - 1;
        var issues = OrdnanceAssembly.Issue.values();
        if (code < 0 || code >= issues.length) return null;
        return issues[code].text();
    }

    public Component assemblyLocation() {
        long packed = 0;
        for (int i = OrdnanceEntity.ASSEMBLY_POS; i < OrdnanceEntity.DATA_COUNT; i++)
            packed |= (data.get(i) & 0xffffL) << ((i - OrdnanceEntity.ASSEMBLY_POS) * Short.SIZE);
        var pos = BlockPos.of(packed);
        return SteamOrdnance.text("assembly.location", pos.getX(), pos.getY(), pos.getZ());
    }

    public int required(int input) { return data.get(7 + input); }
    public ItemStack stock(int input) { return getSlot(OrdnanceEntity.stockSlot(input)).getItem(); }
    public boolean legacyStock(int input) {
        var stack = stock(input);
        return !stack.isEmpty() && !stack.is(SteamOrdnance.material(forge(), input));
    }

    public ItemStack stockIcon(int input) { return OrdnanceEntity.materialIcon(forge(), input); }

    private static boolean stockSlot(int index) {
        return OrdnanceEntity.portForSlot(index) >= 0;
    }

    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !stockSlot(slot.index) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override public boolean stillValid(Player player) { return machine == null || machine.canUse(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var source = slot.getItem();
        var copy = source.copy();
        boolean moved = false;
        if (index < OrdnanceEntity.SLOTS) {
            moved = moveItemStackTo(source, OrdnanceEntity.SLOTS, slots.size(), true);
        } else {
            if (OrdnanceEntity.acceptsBlueprint(forge(), source))
                moved = moveItemStackTo(source, OrdnanceEntity.BLUEPRINT, OrdnanceEntity.BLUEPRINT + 1, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, source);
        return copy;
    }
}
