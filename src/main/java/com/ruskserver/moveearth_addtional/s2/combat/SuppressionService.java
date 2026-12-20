package com.ruskserver.moveearth_addtional.s2.combat;

import com.ruskserver.moveearth_addtional.CompatEventHandler;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.tacz.guns.entity.EntityKineticBullet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import java.util.Map;
import java.util.UUID;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.network.chat.Component;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class SuppressionService {
    private static final Map<ServerPlayer, Active> ACTIVE = new WeakHashMap<>();
    private static final double RANGE = 2.5;
    private static final class Active {
        final SuppressionState state = new SuppressionState();
        final AssistCredit credit = new AssistCredit();
        boolean dirty;
    }

    static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isCreative()
                && !CompatEventHandler.isPlayerDown(player);
    }

    static boolean opposed(ServerPlayer from, ServerPlayer to, EntityKineticBullet bullet) {
        var matches = PvpMatchManager.INSTANCE;
        if (matches.isActive(from) || matches.isActive(to)) {
            return matches.isActive(from) && matches.isActive(to) && matches.team(from) != matches.team(to);
        }
        if (!from.canHarmPlayer(to) || from.isAlliedTo(to) || !from.server.isPvpAllowed()) return false;
        var nations = NationSavedData.get(from.server);
        var a = nations.nationIdFor(from.getUUID()).orElse(null);
        var b = nations.nationIdFor(to.getUUID()).orElse(null);
        return (a == null || !a.equals(b)) && !nations.isAllied(a, b)
                && !PeaceTerritoryShieldService.blocksSuppression(to, bullet);
    }

    // Consume the already clipped TaCZ segment. Only nearby candidates pay for a visibility check.
    public static IntSet pass(EntityKineticBullet bullet, Vec3 start, Vec3 end, IntSet seen) {
        var from = RealPlayers.real(bullet.getOwner());
        if (from == null || from.level() != bullet.level() || from.serverLevel().players().size() < 2) return seen;
        Vec3 delta = end.subtract(start);
        double length2 = delta.lengthSqr();
        if (!Double.isFinite(length2) || length2 < 1e-8) return seen;
        double minX = Math.min(start.x, end.x) - RANGE, maxX = Math.max(start.x, end.x) + RANGE;
        double minZ = Math.min(start.z, end.z) - RANGE, maxZ = Math.max(start.z, end.z) + RANGE;
        for (ServerPlayer target : from.serverLevel().players()) {
            if (target == from || target.getX() < minX || target.getX() > maxX
                    || target.getZ() < minZ || target.getZ() > maxZ || RealPlayers.real(target) == null
                    || (seen != null && seen.contains(target.getId()))) continue;
            Vec3 eye = target.getEyePosition();
            double fraction = Math.clamp(eye.subtract(start).dot(delta) / length2, 0d, 1d);
            Vec3 closest = start.add(delta.scale(fraction));
            double d2 = closest.distanceToSqr(eye);
            if (d2 >= RANGE * RANGE || !eligible(target) || !opposed(from, target, bullet)) continue;
            if (target.level().clip(new ClipContext(eye, closest, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, target)).getType() != HitResult.Type.MISS) continue;
            if (seen == null) seen = new IntArraySet(2);
            seen.add(target.getId());
            add(target, from, .24f * (1 - (float)(Math.sqrt(d2) / RANGE)));
        }
        return seen;
    }

    private static void add(ServerPlayer target, ServerPlayer from, float amount) {
        Active active = ACTIVE.computeIfAbsent(target, ignored -> new Active());
        active.state.add(target.level().getGameTime(), amount);
        active.credit.add(from.getUUID(), target.level().getGameTime(), amount);
        active.dirty = true;
    }

    private record Pending(UUID killer, UUID helper) {}
    private static final Map<ServerPlayer, Pending> DOWN = new WeakHashMap<>();

    private static boolean friendly(ServerPlayer a, ServerPlayer b) {
        var matches = PvpMatchManager.INSTANCE;
        if (matches.isActive(a) || matches.isActive(b))
            return matches.isActive(a) && matches.isActive(b) && matches.team(a) == matches.team(b);
        var data = NationSavedData.get(a.server);
        var first = data.nationIdFor(a.getUUID()).orElse(null);
        var second = data.nationIdFor(b.getUUID()).orElse(null);
        return a.isAlliedTo(b) || (first != null && first.equals(second)) || data.isAllied(first, second);
    }

    private static boolean valid(ServerPlayer target, ServerPlayer killer, ServerPlayer helper) {
        var matches = PvpMatchManager.INSTANCE;
        return killer != null && helper != null && killer != target && helper != killer && helper != target
                && helper.level() == target.level() && killer.level() == target.level()
                && matches.isActive(target) == matches.isActive(killer)
                && !helper.isCreative() && !helper.isSpectator() && !killer.isCreative()
                && !target.isCreative() && !friendly(killer, target) && !friendly(helper, target)
                && friendly(killer, helper);
    }

    private static Pending select(ServerPlayer target, ServerPlayer killer, Active active) {
        if (active == null || killer == null) return null;
        long now = target.level().getGameTime();
        if (active.state.level(now) <= .25f) return null;
        UUID id = active.credit.best(now, killer.getUUID(),
                key -> valid(target, killer, target.server.getPlayerList().getPlayer(key)));
        return id == null ? null : new Pending(killer.getUUID(), id);
    }

    public static void finish(ServerPlayer target, ServerPlayer killer) {
        Pending pending = DOWN.remove(target);
        if (pending == null) pending = select(target, RealPlayers.real(killer), ACTIVE.get(target));
        clear(target);
        if (pending == null || (killer != null && !killer.getUUID().equals(pending.killer()))) return;
        var players = target.server.getPlayerList();
        var helper = players.getPlayer(pending.helper());
        if (valid(target, players.getPlayer(pending.killer()), helper))
            helper.displayClientMessage(MoveEarthMessage.success(
                    Component.translatable("moveearth_addtional.combat.assist")), true);
    }

    public static void reset(ServerPlayer target) {
        DOWN.remove(target);
        clear(target);
    }

    public static float spread(ServerPlayer player) {
        Active active = ACTIVE.get(player);
        return active == null ? 1 : SuppressionState.spread(active.state.level(player.level().getGameTime()));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (DOWN.containsKey(player) && player.isAlive() && !CompatEventHandler.isPlayerDown(player))
            DOWN.remove(player);
        Active active = ACTIVE.get(player);
        if (active == null) return;
        if (CompatEventHandler.isPlayerDown(player)) {
            Pending award = select(player, RealPlayers.real(player.getKillCredit()), active);
            if (award != null) DOWN.put(player, award);
            clear(player);
            return;
        }
        float value = active.state.level(player.level().getGameTime());
        if (value <= 0 || !eligible(player)) {
            clear(player);
        } else if (active.dirty) {
            SuppressionSignal.send(player, value);
            active.dirty = false;
        }
    }

    private static void clear(ServerPlayer player) {
        if (ACTIVE.remove(player) != null) SuppressionSignal.send(player, 0);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reset(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) { ACTIVE.remove(player); DOWN.remove(player); }
    }
}
