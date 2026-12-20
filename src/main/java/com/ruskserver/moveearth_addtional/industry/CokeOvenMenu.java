package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static com.ruskserver.moveearth_addtional.industry.CokeOvenEntity.*;

public final class CokeOvenMenu extends MachineMenu {
    public static final int SLOT_Y = 34;
    public static final int COAL_X = 40, CHARCOAL_X = 64, OUTPUT_X = 120;

    private final CokeOvenEntity oven;
    private final boolean blastFurnace;
    private final DataSlot progress = DataSlot.standalone();

    CokeOvenMenu(int id, Inventory inventory) {
        this(id, inventory, null, false);
    }

    CokeOvenMenu(int id, Inventory playerInventory, CokeOvenEntity oven, boolean blastFurnace) {
        super(blastFurnace ? StoneAge.BLAST_FURNACE_MENU.get() : StoneAge.MENU.get(), id, oven, OUTPUT);
        this.oven = oven;
        this.blastFurnace = blastFurnace;
        Container container = oven == null ? new SimpleContainer(SLOTS) : oven.inventory();
        addSlot(new Slot(container, COAL, COAL_X, SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return accepts(blastFurnace, COAL, stack); }
        });
        addSlot(new Slot(container, CHARCOAL, CHARCOAL_X, SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return accepts(blastFurnace, CHARCOAL, stack); }
        });
        addSlot(new Slot(container, OUTPUT, OUTPUT_X, SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 65 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(playerInventory, col, 8 + col * 18, 123));
        addDataSlot(progress);
    }

    public int progress() { return progress.get(); }

    public int duration() { return CokeOvenEntity.duration(blastFurnace); }

    @Override public void broadcastChanges() {
        if (oven != null) progress.set(oven.progress());
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) { return oven == null || oven.canUse(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player)) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        boolean moved;
        if (index < SLOTS) moved = moveItemStackTo(stack, SLOTS, slots.size(), true);
        else if (accepts(blastFurnace, COAL, stack)) moved = moveItemStackTo(stack, COAL, COAL + 1, false);
        else if (accepts(blastFurnace, CHARCOAL, stack)) moved = moveItemStackTo(stack, CHARCOAL, CHARCOAL + 1, false);
        else if (index < SLOTS + 27) moved = moveItemStackTo(stack, SLOTS + 27, slots.size(), false);
        else moved = moveItemStackTo(stack, SLOTS, SLOTS + 27, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
