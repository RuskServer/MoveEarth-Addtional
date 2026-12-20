package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Records successful input changes from the real container click path, including drag and shift-click. */
public abstract class MachineMenu extends AbstractContainerMenu {
    private final int[] clocks;
    private final BlockEntity controller;
    private final MachineLanes lanes;

    MachineMenu(MenuType<?> type, int id, BlockEntity controller, int inputSlots) {
        this(type, id, controller, new MachineLanes(1, inputSlots));
    }

    MachineMenu(MenuType<?> type, int id, BlockEntity controller, MachineLanes lanes) {
        super(type, id);
        this.controller = controller;
        this.lanes = lanes;
        clocks = new int[lanes.rows()];
        for(int i=0;i<clocks.length;i++){
            final int row=i;
            addDataSlot(new net.minecraft.world.inventory.DataSlot(){
                @Override public int get(){
                    if(controller==null)return clocks[row];
                    var clock=clock(rowController(row));
                    return clock==null?0:clock.display();
                }
                @Override public void set(int value){clocks[row]=value;}
            });
        }
    }

    private static ProductionClock clock(BlockEntity be){
        return be instanceof ClockHost host ? host.productionClock() : null;
    }

    public int clockDisplay(int row){return clocks[row];}

    @Override public boolean clickMenuButton(Player player,int button){
        int row = lanes.buttonRow(button);
        if (!(player instanceof ServerPlayer server) || row < 0 || !stillValid(player)) return false;
        var target=rowController(row);
        var clock=clock(target);
        if(clock==null || target.isRemoved() || target.getLevel()!=server.serverLevel()
                || !server.serverLevel().mayInteract(player,target.getBlockPos())
                || !MachineAccess.permitted(server,target.getBlockPos()))return false;
        clock.limit(button%4);
        target.setChanged();
        broadcastChanges();
        return true;
    }

    BlockEntity rowController(int row) { return controller; }

    @Override
    public final void clicked(int slot, int button, ClickType click, Player player) {
        if (controller == null || !(player instanceof ServerPlayer server)) {
            super.clicked(slot, button, click, player);
            return;
        }
        if (!stillValid(player)) return;
        int inputSlots = lanes.inputs();
        var before = new ItemStack[inputSlots];
        for (int i = 0; i < inputSlots; i++) before[i] = getSlot(i).getItem().copy();
        super.clicked(slot, button, click, player);
        for (int row = 0; row < lanes.rows(); row++) {
            var target = rowController(row);
            if (target == null) continue;
            for (int input = 0; input < lanes.inputsPerRow(); input++) {
                int slotIndex = lanes.inputSlot(row, input);
                var after = getSlot(slotIndex).getItem();
                var old = before[slotIndex];
                if (!after.isEmpty() && (after.getCount() > old.getCount()
                        || !ItemStack.isSameItemSameComponents(old, after))) {
                    MachineTracking.playerInput(target, server);
                    break;
                }
            }
        }
    }
}
