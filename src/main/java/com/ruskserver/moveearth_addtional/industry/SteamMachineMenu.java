package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class SteamMachineMenu extends MachineMenu {
    public static final int SLOT_Y = 40;
    public static final int PRIMARY_X = 66, SECONDARY_X = 90, OUTPUT_X = 144, EMPTY_BUCKET_X = 168;

    private final SteamMachineEntity machine;
    private final ContainerData data;
    private final SteamComplex opened;
    SteamMachineMenu(int id, Inventory inventory) { this(id, inventory, null); }
    SteamMachineMenu(int id, Inventory playerInventory, SteamMachineEntity machine) {
        super(SteamAge.MENU.get(), id, machine, 3);
        this.machine = machine;
        opened=machine==null?null:machine.complex();
        Container inventory = machine == null ? new SimpleContainer(SteamMachineEntity.SLOTS) : machine.inventory();
        data = machine == null ? new SimpleContainerData(18) : new ContainerData() {
            public int get(int index) { return machine.data(index); }
            public void set(int index, int value) {}
            public int getCount() { return 18; }
        };
        for (int i = 0; i < 3; i++) {
            final int slot = i;
            addSlot(new Slot(inventory, i, i == 0 ? PRIMARY_X : SECONDARY_X, SLOT_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return accepts(slot,stack); }
                @Override public boolean isActive() {
                    return switch (slot) {
                        case 1 -> kind() == SteamAge.Kind.BOILER || kind().twoMaterials();
                        case 2 -> kind() == SteamAge.Kind.WASHER;
                        default -> true;
                    };
                }
            });
        }
        for (int i = 3; i < SteamMachineEntity.SLOTS; i++) {
            final boolean bucketOutput = i == 4, bonus=i==5;
            addSlot(new Slot(inventory, i, bucketOutput ? EMPTY_BUCKET_X : OUTPUT_X, bonus ? 20 : SLOT_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean isActive() {
                    if(bonus)return complex()!=null && complex().secondary() || hasItem();
                    return bucketOutput ? kind() == SteamAge.Kind.BOILER || kind() == SteamAge.Kind.WASHER
                            : kind() != SteamAge.Kind.BOILER;
                }
            });
        }
        addPlayerSlots(playerInventory, this::addSlot);
        addDataSlots(data);
    }
    static void addPlayerSlots(Inventory playerInventory, java.util.function.Consumer<Slot> addSlot) {
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot.accept(new Slot(playerInventory, 9 + row * 9 + col, 16 + col * 18, 94 + row * 18));
        for (int col = 0; col < 9; col++) addSlot.accept(new Slot(playerInventory, col, 16 + col * 18, 152));
    }

    private SteamComplex complex(){
        int id=value(14);
        return id>0 && id<=SteamComplex.values().length?SteamComplex.values()[id-1]:null;
    }
    private boolean accepts(int slot,ItemStack stack){
        var t=complex();
        return t==null?SteamProcessing.accepts(kind(),slot,stack):t.accepts(slot,stack);
    }
    public SteamAge.Kind kind() { return SteamAge.Kind.values()[Math.clamp(data.get(0), 0, SteamAge.Kind.values().length - 1)]; }
    public boolean electric() { return (value(7)&1)!=0; }
    public int gaugeLevel() { return electric()?value(11):value(3); }
    public int gaugeCapacity() {
        if(electric()) return MachineDrive.BUFFER;
        int normal=complex()==null?SteamProcessing.steamGaugeMaximum(kind()):SteamMachineEntity.STEAM_CAPACITY;
        if(value(8)>0) {
            int base=normal/SteamProcessing.STEAM_BUFFER_TICKS;
            normal=MachineDrive.stepCost(base,value(8)/25)*SteamProcessing.STEAM_BUFFER_TICKS*3;
        }
        return Math.clamp(normal,gaugeLevel(),SteamMachineEntity.STEAM_CAPACITY);
    }
    public int value(int index) { return data.get(index); }
    @Override public boolean stillValid(Player player) { return machine == null || machine.complex()==opened && machine.canUse(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        boolean moved = false;
        if (index < SteamMachineEntity.SLOTS) moved = moveItemStackTo(stack, SteamMachineEntity.SLOTS, slots.size(), true);
        else {
            for (int input = 0; input < 3 && !moved; input++)
                if (accepts(input,stack)) moved = moveItemStackTo(stack, input, input + 1, false);
            if (!moved) moved = index < SteamMachineEntity.SLOTS + 27
                    ? moveItemStackTo(stack, SteamMachineEntity.SLOTS + 27, slots.size(), false)
                    : moveItemStackTo(stack, SteamMachineEntity.SLOTS, SteamMachineEntity.SLOTS + 27, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
