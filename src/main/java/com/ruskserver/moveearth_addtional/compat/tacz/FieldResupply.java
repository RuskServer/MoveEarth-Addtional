package com.ruskserver.moveearth_addtional.compat.tacz;

import com.ruskserver.moveearth_addtional.jobs.Soldier;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static com.ruskserver.moveearth_addtional.compat.tacz.FieldAmmo.*;
import static com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment.*;

public final class FieldResupply {
    private FieldResupply() {}
    private record Kind(ResourceLocation id, boolean ap) {}
    private record Entry(int slot, ItemStack stack, int count, Info gun) {}
    public record Plan(Map<Integer,ItemStack> returns, Map<Integer,ItemStack> drops, List<ItemStack> extra) {}
    public static Plan prepare(ServerPlayer player) {
        var soldier=Soldier.of(player);
        var inv = player.getInventory();
        var plan = new Plan(new LinkedHashMap<>(), new LinkedHashMap<>(), new ArrayList<>());
        var groups = new LinkedHashMap<Kind,List<Entry>>();
        var largest = new HashMap<ResourceLocation,Info>();
        var reserves = new HashMap<ResourceLocation,Integer>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var source = inv.getItem(i);
            if (!(source.getItem() instanceof IGun) || !com.ruskserver.moveearth_addtional.s2.combat.DeathEquipment.retains(source)) continue;
            var stack = source.copy();
            set(stack, condition(stack).death(soldier.wearReduction()));
            plan.returns.put(i, stack);
            var gun = info(stack);
            if (gun == null || restricted(soldier.role(),stack)) continue;
            largest.merge(gun.id(), gun, (a,b) -> a.capacity() >= b.capacity() ? a : b);
            groups.computeIfAbsent(new Kind(gun.id(), ap(stack)), k -> new ArrayList<>())
                    .add(new Entry(i, stack, gun.physical(), gun));
        }
        for (int i = 0; i < inv.getContainerSize() && !largest.isEmpty(); i++) {
            var s = inv.getItem(i);
            var id = s.getItem() instanceof IAmmo a ? a.getAmmoId(s)
                    : s.getItem() instanceof IAmmoBox b ? b.getAmmoId(s) : null;
            if (id == null || !largest.containsKey(id)) continue;
            int count = realReserve(s, id);
            if (count > 0) groups.computeIfAbsent(new Kind(id, ap(s)), k -> new ArrayList<>())
                    .add(new Entry(i, s, count, null));
        }
        groups.forEach((kind, entries) -> {
            int budget = entries.stream().mapToInt(Entry::count).sum() / 2;
            for (Entry e : entries) {
                int keep = Math.min(e.count, budget);
                budget -= keep;
                int lost = e.count - keep;
                if (e.gun != null) {
                    int full = Math.max(keep, e.gun.capacity() + (e.gun.chamber() ? 1 : 0));
                    e.gun.fill(full);
                    ap(e.stack, kind.ap && keep > 0);
                    bind(e.stack, player.getUUID(), full - keep, 0);
                    while (lost > 0) {
                        var out = loose(kind.id, kind.ap, 1);
                        out.setCount(Math.min(lost, Math.max(1, out.getMaxStackSize())));
                        plan.extra.add(out);
                        lost -= out.getCount();
                    }
                } else if (keep > 0) {
                    reserves.merge(kind.id, keep, Integer::sum);
                    if (e.stack.getItem() instanceof IAmmoBox box) {
                        var remaining = e.stack.copy();
                        box.setAmmoCount(remaining, lost);
                        plan.drops.put(e.slot, remaining);
                        while (keep > 0) {
                            var out = loose(kind.id, false, 1);
                            out.setCount(Math.min(keep, Math.max(1, out.getMaxStackSize())));
                            plan.returns.put(-1 - plan.returns.size(), out);
                            keep -= out.getCount();
                        }
                    } else {
                        plan.returns.put(e.slot, e.stack.copyWithCount(keep));
                        plan.drops.put(e.slot, e.stack.copyWithCount(lost));
                    }
                }
            }
        });
        largest.forEach((id, gun) -> bind(gun.stack(), player.getUUID(), issued(gun.stack()),
                Math.max(0, soldier.supplyCap(gun.capacity()) - reserves.getOrDefault(id, 0))));
        return plan;
    }

    // Called at the confirmed death loot boundary, after cancellation checks.
    public static void reward(ServerPlayer player, UUID victim) {
        if (player.isCreative() || player.getUUID().equals(victim) || PvpMatchManager.INSTANCE.isActive(player)) return;
        var held = player.getMainHandItem();
        var gun = info(held);
        if (gun == null || restricted(Soldier.role(player),held) || foreign(held, player)) return;
        long now = player.server.overworld().getGameTime();
        var log = player.getPersistentData().getCompound("moveearth_supply_kills");
        for (String key : List.copyOf(log.getAllKeys())) if (log.getLong(key) <= now) log.remove(key);
        if (log.contains(victim.toString())) return;
        int stock = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var s = inventory.getItem(slot);
            stock += realReserve(s, gun.id());
            if (reserve(s) > 0 && !foreign(s, player)) {
                var other = info(s);
                if (other != null && gun.id().equals(other.id())) stock += reserve(s);
            }
        }
        int add = Math.min(gun.capacity(), Soldier.of(player).supplyCap(gun.capacity()) - stock);
        if (add <= 0) return;
        bind(held, player.getUUID(), issued(held), reserve(held) + add);
        log.putLong(victim.toString(), now + 1200);
        player.getPersistentData().put("moveearth_supply_kills", log);
    }
}
