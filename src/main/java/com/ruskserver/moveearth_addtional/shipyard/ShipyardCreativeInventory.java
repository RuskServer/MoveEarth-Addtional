package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;

/** Server authority for the vanilla creative inventory used by an isolated design session. */
public final class ShipyardCreativeInventory {
    private static final java.util.Map<ServerPlayer,Integer> LAST_RESYNC=new java.util.WeakHashMap<>();
    private ShipyardCreativeInventory() { }

    public static boolean authorized(ServerPlayer player) {
        if (!ShipyardService.inDesign(player) || !player.isCreative()) return false;
        var session = ShipyardStore.get(player.server).session(player.getUUID());
        if (!session.hasUUID("Design")) return false;
        var nation = ShipyardStore.get(player.server).designNation(session.getUUID("Design"));
        return nation != null && nation.equals(ShipyardService.nation(player))
                && NationSavedData.get(player.server).can(player.getUUID(), S2Permission.MANAGE_REINFORCEMENT);
    }

    public static boolean allowedSlot(int slot) {
        return slot >= 9 && slot <= 45; // main inventory, hotbar and offhand; no crafting or equipment slots.
    }

    /** Do not run vanilla's block-entity NBT lookup on client-supplied creative items. */
    public static boolean setSlot(ServerPlayer player, int slot, ItemStack stack) {
        if (!authorized(player) || !allowedSlot(slot) || !ShipyardPalette.allowedStack(stack)) {
            resync(player);
            return false;
        }
        player.inventoryMenu.getSlot(slot).setByPlayer(stack.copy());
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public static void select(ServerPlayer player, int index) {
        if (!authorized(player) || index < 0 || index >= ShipyardPalette.blocks().size()) return;
        ItemStack stack = new ItemStack(ShipyardPalette.blocks().get(index));
        stack.setCount(stack.getMaxStackSize());
        player.getInventory().setItem(player.getInventory().selected, stack);
        resync(player);
    }

    public static void playerAction(ServerPlayer player, ServerboundPlayerActionPacket.Action action) {
        if (!authorized(player)) { resync(player); return; }
        switch (action) {
            case SWAP_ITEM_WITH_OFFHAND -> {
                ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
                if (ShipyardPalette.allowedStack(main) && ShipyardPalette.allowedStack(off)) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, off.copy());
                    player.setItemInHand(InteractionHand.OFF_HAND, main.copy());
                }
            }
            case DROP_ITEM -> player.getMainHandItem().shrink(1);
            case DROP_ALL_ITEMS -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            default -> { } // Block destruction/interaction uses the bounded design-edit path, not vanilla world writes.
        }
        resync(player);
    }

    public static void resync(ServerPlayer player) {
        player.inventoryMenu.broadcastChanges();
        int tick=player.server.getTickCount();
        if(java.util.Objects.equals(LAST_RESYNC.put(player,tick),tick))return;
        player.inventoryMenu.broadcastFullState();
    }

    public static void loadHotbar(ServerPlayer player, java.util.UUID designId) {
        CompoundTag saved = ShipyardStore.get(player.server).entry("Palettes", designId.toString());
        for (int i = 0; i < 9; i++) {
            ItemStack stack = ItemStack.EMPTY;
            if (saved.isEmpty()) {
                if (i < ShipyardPalette.blocks().size()) stack = new ItemStack(ShipyardPalette.blocks().get(i));
            } else {
                var id = net.minecraft.resources.ResourceLocation.tryParse(saved.getString("Slot" + i));
                if (id != null) stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
                if (!ShipyardPalette.allowedStack(stack)) stack = ItemStack.EMPTY;
            }
            if (!stack.isEmpty()) stack.setCount(stack.getMaxStackSize());
            player.getInventory().setItem(i, stack);
        }
        player.getInventory().selected = Math.max(0, Math.min(8, saved.getInt("Selected")));
        resync(player);
    }

    public static void saveHotbar(ServerPlayer player, java.util.UUID designId) {
        CompoundTag saved = new CompoundTag();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && ShipyardPalette.allowedStack(stack))
                saved.putString("Slot" + i, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
        saved.putInt("Selected", player.getInventory().selected);
        ShipyardStore.get(player.server).put("Palettes", designId.toString(), saved);
    }
}
