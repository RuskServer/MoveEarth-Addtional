package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;

import com.ruskserver.moveearth_addtional.industry.MachineAccess;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AmmoStoreMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(Registries.MENU, "moveearth_addtional");
    public static final java.util.function.Supplier<MenuType<AmmoStoreMenu>> TYPE = TYPES.register("ammo_store",
            () -> new MenuType<>(AmmoStoreMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static void register(net.neoforged.bus.api.IEventBus bus) { TYPES.register(bus); }
    public static final int PAGE = 27;
    private final AmmoStore origin;
    private final List<AmmoStore> cells;
    private final DataSlot page = DataSlot.standalone(), count = DataSlot.standalone(), locked = DataSlot.standalone();

    private AmmoStoreMenu(int id, Inventory inventory) { this(id, inventory, null, List.of()); }

    AmmoStoreMenu(int id, Inventory inventory, AmmoStore origin, List<AmmoStore> cells) {
        super(TYPE.get(), id);
        this.origin = origin;
        this.cells = cells;
        count.set(cells.size()*AmmoStore.RACKS);
        locked.set(origin != null && origin.ready ? 1 : 0);
        addDataSlot(page);
        addDataSlot(count);
        addDataSlot(locked);
        var mirror = new SimpleContainer(PAGE);
        if (origin == null) BulkInventory.markClientChest(mirror);
        for (int i = 0; i < PAGE; i++) {
            final int index = i;
            addSlot(new Slot(mirror, i, 8 + i%9*18, 20 + i/9*18) {
                private int address() { return page.get()*PAGE + index; }
                private SimpleContainer rack() { return cells.get(address()/AmmoStore.RACKS).racks; }
                @Override public boolean isActive() { return address() < count.get(); }
                @Override public ItemStack getItem() {
                    return origin == null ? super.getItem() : isActive() ? rack().getItem(address()%AmmoStore.RACKS) : ItemStack.EMPTY;
                }
                @Override public void set(ItemStack stack) {
                    if (origin == null) super.set(stack);
                    else if (isActive()) rack().setItem(address()%AmmoStore.RACKS, stack);
                }
                @Override public ItemStack remove(int amount) {
                    return origin == null ? super.remove(amount) : isActive() ? rack().removeItem(address()%AmmoStore.RACKS, amount) : ItemStack.EMPTY;
                }
                @Override public void setChanged() {
                    if (origin != null && isActive()) rack().setChanged();
                    else super.setChanged();
                }
                @Override public boolean mayPlace(ItemStack stack) {
                    return isActive() && !locked() && AmmoStore.caliber(stack) > 0
                            && BulkInventory.fitsRack(index, Math.min(3, (count.get()-page.get()*PAGE)/9),
                                    stack, j -> slots.get(j).getItem());
                }
            });
        }
        for (int i=0; i<27; i++) addSlot(new Slot(inventory,9+i,8+i%9*18,98+i/9*18));
        for (int i=0; i<9; i++) addSlot(new Slot(inventory,i,8+i*18,156));
    }

    public int page() { return page.get(); }
    public int pages() { return Math.max(1,(count.get()+PAGE-1)/PAGE); }
    public int capacity() { return count.get(); }
    public boolean locked() { return locked.get()!=0; }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (button < 0 || button >= pages() || !getCarried().isEmpty() || !stillValid(player)) return false;
        page.set(button);
        broadcastChanges();
        return true;
    }
    static boolean permitted(ServerPlayer p, List<AmmoStore> cells) {
        return cells.stream().allMatch(c -> MachineAccess.permitted(p,c.getBlockPos()));
    }
    @Override public boolean stillValid(Player player) {
        return origin == null || player instanceof ServerPlayer p && origin.getLevel()==p.level()
                && !origin.isRemoved() && AmmoStoreBlock.access(p, origin.getBlockPos())
                && cells.stream().noneMatch(AmmoStore::isRemoved)
                && (p.tickCount%10!=0 || origin.group().equals(cells) && permitted(p,cells));
    }
    private boolean insertRack(ItemStack stack) {
        int before = stack.getCount();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < PAGE && !stack.isEmpty(); i++) {
                var slot = slots.get(i);
                if (slot.hasItem() == (pass == 0)) slot.safeInsert(stack);
            }
        }
        return stack.getCount() < before;
    }

    @Override public ItemStack quickMoveStack(Player p,int index) {
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        if (index < PAGE) {
            if (!moveItemStackTo(stack,PAGE,slots.size(),true)) return ItemStack.EMPTY;
        } else if (locked() || AmmoStore.caliber(stack)==0 || !insertRack(stack)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(p,stack);
        return before;
    }
}
