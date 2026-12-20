package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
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
        if (!authorized(player) || !allowedSlot(slot) || !allowedStack(player, stack)) {
            resync(player);
            return false;
        }
        player.inventoryMenu.getSlot(slot).setByPlayer(stack.copy());
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public static boolean allowedStack(ServerPlayer player, ItemStack stack) {
        return ShipyardPalette.allowedStack(stack, ShipyardStore.get(player.server).palette());
    }

    public static void select(ServerPlayer player, String part) {
        if (!authorized(player)) return;
        ItemStack stack;
        if (part.contains(":")) {
            var id = ResourceLocation.tryParse(part);
            if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) return;
            stack = new ItemStack(BuiltInRegistries.BLOCK.get(id));
        } else {
            // Older clients index the bundled list. Keep its order independent of world overrides.
            int index;
            try { index = Integer.parseInt(part); } catch (NumberFormatException e) { return; }
            var defaults = ShipyardPalette.blocks();
            if (index < 0 || index >= defaults.size()) return;
            stack = new ItemStack(defaults.get(index));
        }
        if (stack.isEmpty() || !allowedStack(player, stack)) return;
        stack.setCount(stack.getMaxStackSize());
        player.getInventory().setItem(player.getInventory().selected, stack);
        resync(player);
    }

    public static void playerAction(ServerPlayer player, ServerboundPlayerActionPacket.Action action) {
        if (!authorized(player)) { resync(player); return; }
        switch (action) {
            case SWAP_ITEM_WITH_OFFHAND -> {
                ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
                if (allowedStack(player, main) && allowedStack(player, off)) {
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
        var defaults = saved.isEmpty() ? ShipyardPalette.blocks(ShipyardStore.get(player.server).palette())
                : java.util.List.<net.minecraft.world.level.block.Block>of();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = ItemStack.EMPTY;
            if (saved.isEmpty()) {
                if (i < defaults.size()) stack = new ItemStack(defaults.get(i));
            } else {
                var id = net.minecraft.resources.ResourceLocation.tryParse(saved.getString("Slot" + i));
                if (id != null) stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
                if (!allowedStack(player, stack)) stack = ItemStack.EMPTY;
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
            if (!stack.isEmpty() && allowedStack(player, stack))
                saved.putString("Slot" + i, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
        saved.putInt("Selected", player.getInventory().selected);
        ShipyardStore.get(player.server).put("Palettes", designId.toString(), saved);
    }

    static void removeExcluded(ServerPlayer player, ShipyardPaletteSettings settings) {
        if (!authorized(player)) return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (!ShipyardPalette.allowedStack(inventory.getItem(i), settings)) inventory.setItem(i, ItemStack.EMPTY);
        }
        resync(player);
    }
}
