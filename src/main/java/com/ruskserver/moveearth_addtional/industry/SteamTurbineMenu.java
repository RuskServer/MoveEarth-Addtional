package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class SteamTurbineMenu extends AbstractContainerMenu {
    private final SteamTurbineEntity turbine;
    private final DataSlot steam = addDataSlot(DataSlot.standalone());
    private final DataSlot steamCapacity = addDataSlot(DataSlot.standalone());
    private final DataSlot energy = addDataSlot(DataSlot.standalone());
    private final DataSlot energyCapacity = addDataSlot(DataSlot.standalone());
    private final DataSlot generation = addDataSlot(DataSlot.standalone());
    private final DataSlot full = addDataSlot(DataSlot.standalone());

    private final DataSlot flags = addDataSlot(DataSlot.standalone());
    private final DataSlot boost = addDataSlot(DataSlot.standalone());
    private final DataSlot drives = addDataSlot(DataSlot.standalone());
    private final DataSlot heat = addDataSlot(DataSlot.standalone());
    private final DataSlot risk = addDataSlot(DataSlot.standalone());
    private final DataSlot cooling = addDataSlot(DataSlot.standalone());

    private final DataSlot temperature=addDataSlot(DataSlot.standalone());
    private final DataSlot layout=addDataSlot(DataSlot.standalone());
    public int layoutFlags(){return layout.get();}
    private final DataSlot exposure=addDataSlot(DataSlot.standalone());
    public int temperature(){return temperature.get();}
    public int exposure(){return exposure.get();}

    SteamTurbineMenu(int id, Inventory inventory) { this(id, inventory, null); }

    SteamTurbineMenu(int id, Inventory inventory, SteamTurbineEntity turbine) {
        super(EarlyElectricalAge.TURBINE_MENU.get(), id);
        this.turbine = turbine;
        SteamMachineMenu.addPlayerSlots(inventory, this::addSlot);
        updateReadings();
    }

    @Override public void broadcastChanges() {
        updateReadings();
        super.broadcastChanges();
    }

    private void updateReadings() {
        if (turbine == null) return;
        steam.set(turbine.steamStored());
        steamCapacity.set(turbine.steamCapacity());
        energy.set(turbine.getEnergyStored());
        energyCapacity.set(turbine.getMaxEnergyStored());
        generation.set(turbine.generationRate());
        var drive=turbine.drive;
        temperature.set(drive.survey.temperature());
        exposure.set(drive.survey.packed());
        layout.set(drive.layoutFlags());
        flags.set(drive.flags());
        boost.set(drive.speed()*25);
        drives.set(drive.drives);
        heat.set(drive.heatPercent());
        risk.set(drive.risk());
        cooling.set(drive.paused && drive.accelerated ? 1 : 0);
        full.set(turbine.hasRoomForGeneration() ? 0 : 1);
    }

    public int flags() { return flags.get(); }
    public int boost() { return boost.get(); }
    public int drives() { return drives.get(); }
    public int heat() { return heat.get(); }
    public int risk() { return risk.get(); }
    public boolean cooling() { return cooling.get()!=0; }
    public int steam() { return steam.get(); }
    public int steamCapacity() { return steamCapacity.get(); }
    public int energy() { return energy.get(); }
    public int energyCapacity() { return energyCapacity.get(); }
    public int generation() { return generation.get(); }
    public boolean full() { return full.get() != 0; }

    @Override public boolean stillValid(Player player) { return turbine == null || turbine.canUse(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < 27 ? moveItemStackTo(stack, 27, 36, false)
                                   : moveItemStackTo(stack, 0, 27, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
