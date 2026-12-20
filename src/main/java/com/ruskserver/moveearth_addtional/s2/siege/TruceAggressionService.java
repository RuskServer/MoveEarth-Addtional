package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;

import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TruceAggressionService {
    private static final Map<Pair, Long> LAST_HIT = new HashMap<>();
    private static final int MAX_PAIRS = 4096;

    /** {@code from} hit {@code to}. */
    private record Pair(UUID from, UUID to) { }

    private TruceAggressionService() {
    }

    /** Damage that went through, between players of two nations. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim) || event.getAmount() <= 0.0F) return;
        ServerPlayer attacker = RealPlayers.attacker(event.getSource());
        if (attacker == null || attacker == victim) return;
        PvpMatchManager pvp = PvpMatchManager.INSTANCE;
        if (pvp.isActive(attacker) || pvp.isActive(victim)) return;
        NationSavedData nations = NationSavedData.get(attacker.server);
        UUID attackerNation = nations.nationIdFor(attacker.getUUID()).orElse(null);
        UUID victimNation = nations.nationIdFor(victim.getUUID()).orElse(null);
        // Driving someone off the nation's own land is defence, whoever struck first.
        UUID land = com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.get(attacker.server)
                .controllingNation(attacker.server, victim.level().dimension().location(), victim.blockPosition())
                .orElse(null);
        if (attackerNation != null && attackerNation.equals(land)) {
            record(attackerNation, victimNation);
            return;
        }
        hit(attacker.server, attacker, attackerNation, victimNation);
    }

    /** A hit that wore down another nation's vehicle. */
    public static void vehicleHit(MinecraftServer server, UUID actorId, UUID attackerNation, UUID vehicleNation) {
        ServerPlayer actor = actorId == null ? null : server.getPlayerList().getPlayer(actorId);
        hit(server, actor, attackerNation, vehicleNation);
    }

    private static void hit(MinecraftServer server, ServerPlayer actor, UUID attackerNation, UUID victimNation) {
        if (attackerNation == null || victimNation == null || attackerNation.equals(victimNation)) return;
        long now = System.currentTimeMillis();
        NationSavedData nations = NationSavedData.get(server);
        SiegeSavedData sieges = SiegeSavedData.get(server);
        Long lastHitByVictim = LAST_HIT.get(new Pair(victimNation, attackerNation));
        if (TruceAggressionPolicy.endsTruce(sieges.isNationSettlementProtected(attackerNation), attackerNation,
                victimNation, nations.isAllied(attackerNation, victimNation),
                lastHitByVictim == null ? 0L : lastHitByVictim, now)) {
            forfeit(server, attackerNation, victimNation, actor);
        }
        record(attackerNation, victimNation);
    }

    private static void record(UUID attackerNation, UUID victimNation) {
        if (attackerNation == null || victimNation == null || attackerNation.equals(victimNation)) return;
        long now = System.currentTimeMillis();
        if (LAST_HIT.size() >= MAX_PAIRS) {
            LAST_HIT.values().removeIf(at -> !TruceAggressionPolicy.defending(at, now));
            if (LAST_HIT.size() >= MAX_PAIRS) LAST_HIT.clear();
        }
        LAST_HIT.put(new Pair(attackerNation, victimNation), now);
    }

    private static void forfeit(MinecraftServer server, UUID nationId, UUID victimNation, ServerPlayer actor) {
        SiegeSavedData.get(server).endNationSettlementTruce(nationId);
        NationSavedData nations = NationSavedData.get(server);
        String name = nations.nation(nationId).map(NationSavedData.Nation::name).orElse("?");
        String victim = nations.nation(victimNation).map(NationSavedData.Nation::name).orElse("?");
        server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.warning(Component.translatable(
                "message.moveearth_addtional.siege.truce_forfeited", name, victim,
                actor == null ? "?" : actor.getGameProfile().getName())), false);
        Moveearth_addtional.LOGGER.info("Rebuilding truce of {} forfeited by attacking {}", name, victim);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_HIT.clear();
    }
}
