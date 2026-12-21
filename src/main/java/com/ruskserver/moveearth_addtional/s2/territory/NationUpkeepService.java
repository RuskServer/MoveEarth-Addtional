package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_NationTreasuryPacket;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationService;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.Account;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.economy.EconomyGateway;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class NationUpkeepService {
    // The network listener survives respawns but is replaced on reconnect.
    private static final java.util.Set<net.minecraft.server.network.ServerGamePacketListenerImpl> DEPOSIT_BYPASS =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void setDepositBypass(ServerPlayer player, boolean enabled) {
        if (enabled) DEPOSIT_BYPASS.add(player.connection);
        else DEPOSIT_BYPASS.remove(player.connection);
    }

    private static final Map<UUID, UpkeepPenalty> LAST_NOTIFIED_PENALTY = new HashMap<>();
    private static final Map<UUID, UpkeepPenalty> TICK_PENALTIES = new HashMap<>();
    private static MinecraftServer penaltyCacheServer;
    private static long penaltyCacheTick = Long.MIN_VALUE;
    private NationUpkeepService() {
    }

    public static boolean canManage(ServerPlayer player) {
        return player.hasPermissions(2)
                || NationSavedData.get(player.server).can(player.getUUID(), S2Permission.MANAGE_TREASURY);
    }

    public static void sendScreen(ServerPlayer player) {
        NationSavedData nations = NationSavedData.get(player.server);
        UUID nationId = nations.nationIdFor(player.getUUID()).orElse(null);
        if (nationId == null) return;
        NationUpkeepSavedData.AccountState state = NationUpkeepSavedData.get(player.server).state(nationId);
        long upkeep = upkeepAmount(player.server, nationId);
        EconomyLedgerSavedData ledger = EconomyLedgerSavedData.get(player.server);
        var tax = com.ruskserver.moveearth_addtional.s2.nation.NationTaxSavedData.get(player.server).rate(nationId);
        java.util.List<String> recent = recentTransactions(ledger, nationId);
        PacketDistributor.sendToPlayer(player, new S2C_NationTreasuryPacket(canManage(player), upkeep,
                S2TerritoryConfig.upkeepCycleHours(),
                ledger.balance(Account.nation(nationId)), ledger.balance(Account.player(player.getUUID())),
                state.nextDueAt(), state.failedPayments(), state.overdueSince(),
                penalty(state, System.currentTimeMillis()), recent, tax.percent(),
                com.ruskserver.moveearth_addtional.s2.nation.NationTaxPolicy.MAX_PERCENT,
                com.ruskserver.moveearth_addtional.s2.nation.NationTaxPolicy.raiseWaitMinutes(
                        tax.lastRaisedAt(), System.currentTimeMillis()), ledger.pendingJobTax(nationId)));
    }

    public static boolean moveFunds(ServerPlayer player, long amount, boolean intoNation) {
        if (amount <= 0L) return false;
        UUID nationId = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        if (nationId == null) return false;
        if (!intoNation && !canManage(player)) return false;
        // Deposits share the new-account limit: otherwise deposit-then-withdraw bypasses it.
        var newAccountTransfers = com.ruskserver.moveearth_addtional.economy.NewAccountTransferSavedData.get(player.server);
        boolean limitedDeposit = intoNation && !DEPOSIT_BYPASS.contains(player.connection);
        long now = System.currentTimeMillis();
        long remaining = limitedDeposit ? newAccountTransfers.remaining(player, now) : Long.MAX_VALUE;
        if (amount > remaining) {
            player.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(
                    com.ruskserver.moveearth_addtional.economy.NewAccountTransferSavedData.limitMessage(player, remaining)));
            return false;
        }
        Account nation = Account.nation(nationId);
        Account personal = Account.player(player.getUUID());
        EconomyLedgerSavedData.Result result = EconomyLedgerSavedData.get(player.server).transfer(
                UUID.randomUUID(), intoNation ? personal : nation, intoNation ? nation : personal,
                amount, intoNation ? "treasury_deposit" : "treasury_withdrawal");
        if (result == EconomyLedgerSavedData.Result.APPLIED && intoNation) {
            if (limitedDeposit) newAccountTransfers.record(player, amount, now);
            com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                    com.ruskserver.moveearth_addtional.advancement.ModCriteria.TREASURY_CONFIGURED);
        }
        return result == EconomyLedgerSavedData.Result.APPLIED;
    }

    /** Operator debug waiver; no ledger transfer or paid-upkeep achievement. */
    public static ClearedDebt clearDebt(MinecraftServer server, UUID nationId, long now) {
        if (nationId == null || NationSavedData.get(server).nation(nationId).isEmpty()) return null;
        var data = NationUpkeepSavedData.get(server);
        var state = data.state(nationId);
        int failures = state.failedPayments();
        long overdue = state.overdueSince(), previousDue = state.nextDueAt();
        data.paymentSucceeded(nationId, now);
        invalidatePenalty(nationId);
        LAST_NOTIFIED_PENALTY.put(nationId, UpkeepPenalty.CURRENT);
        return new ClearedDebt(failures, overdue, previousDue, state.nextDueAt());
    }

    public record ClearedDebt(int failedPayments, long overdueSince, long previousDueAt, long nextDueAt) { }

    public static boolean payNow(ServerPlayer player) {
        if (!canManage(player)) return false;
        UUID nationId = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        if (nationId == null) return false;
        long now = System.currentTimeMillis();
        if (!TerritoryUpkeepPolicy.canPayNow(now, NationUpkeepSavedData.get(player.server).state(nationId).nextDueAt())) {
            player.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.info(
                    net.minecraft.network.chat.Component.translatable("screen.moveearth_addtional.treasury.not_due")));
            return false;
        }
        boolean paid = charge(player.server, nationId, now);
        if (paid) com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                com.ruskserver.moveearth_addtional.advancement.ModCriteria.UPKEEP_PAID);
        return paid;
    }

    /** Atomic nation-to-nation compensation. */
    public static TransferResult transferGold(MinecraftServer server, UUID payerNation,
                                              UUID receiverNation, long amount, UUID transactionId) {
        if (amount < 0L) return TransferResult.INVALID_AMOUNT;
        if (amount == 0L) return TransferResult.SUCCESS;
        if (payerNation == null) return TransferResult.PAYER_ACCOUNT_MISSING;
        if (receiverNation == null) return TransferResult.RECEIVER_ACCOUNT_MISSING;
        return switch (EconomyLedgerSavedData.get(server).transfer(transactionId,
                Account.nation(payerNation), Account.nation(receiverNation), amount,
                "peace_compensation", transactionId)) {
            case APPLIED, ALREADY_APPLIED -> TransferResult.SUCCESS;
            case INSUFFICIENT_FUNDS -> TransferResult.INSUFFICIENT_FUNDS;
            case INVALID -> TransferResult.INVALID_AMOUNT;
            case OVERFLOW, CONFLICT -> TransferResult.DEPOSIT_FAILED;
        };
    }

    public enum TransferResult {
        SUCCESS, INVALID_AMOUNT, PAYER_ACCOUNT_MISSING, RECEIVER_ACCOUNT_MISSING,
        INSUFFICIENT_FUNDS, DEPOSIT_FAILED
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getGameTime() % 1200L != 17L) return;
        long now = System.currentTimeMillis();
        NationUpkeepSavedData data = NationUpkeepSavedData.get(server);
        TerritorySavedData territories = TerritorySavedData.get(server);
        VehicleSavedData vehicles = VehicleSavedData.get(server);
        for (NationSavedData.Nation nation : NationSavedData.get(server).nations().values()) {
            UUID nationId = nation.id();
            if (territories.controlledCoreCount(nationId) <= 0 && vehicles.count(nationId) <= 0) continue;
            data.ensureScheduled(nationId, now);
            var state = data.state(nationId);
            if (now >= state.nextDueAt() && now >= state.nextAttemptAt()) {
                charge(server, nationId, now);
            }
            notifyPenaltyChange(server, nationId, penalty(state, now));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        DEPOSIT_BYPASS.clear();
        LAST_NOTIFIED_PENALTY.clear();
        TICK_PENALTIES.clear();
        penaltyCacheServer = null;
        penaltyCacheTick = Long.MIN_VALUE;
    }

    /** Drops transient notification state when a nation is permanently removed. */
    public static void removeNation(UUID nationId) {
        LAST_NOTIFIED_PENALTY.remove(nationId);
        invalidatePenalty(nationId);
    }

    public static UpkeepPenalty penalty(MinecraftServer server, UUID nationId) {
        long tick = server.overworld().getGameTime();
        if (penaltyCacheServer != server || penaltyCacheTick != tick) {
            TICK_PENALTIES.clear();
            penaltyCacheServer = server;
            penaltyCacheTick = tick;
        }
        return TICK_PENALTIES.computeIfAbsent(nationId, ignored ->
                penalty(NationUpkeepSavedData.get(server).overdueSince(nationId), System.currentTimeMillis()));
    }

    public static int effectiveTerritoryRadius(MinecraftServer server, UUID nationId, int configuredRadius) {
        return UpkeepPenaltyPolicy.effectiveTerritoryRadius(configuredRadius, penalty(server, nationId),
                S2TerritoryConfig.overdueTerritoryRadiusPercent());
    }

    public static long upkeepAmount(MinecraftServer server, UUID nationId) {
        return com.ruskserver.moveearth_addtional.jobs.Administration.limits(server,nationId)
                .charge(baseUpkeep(server,nationId));
    }

    public record ClaimQuote(int added, long before, long after) {}

    static ClaimQuote estimate(MinecraftServer server, UUID nation, net.minecraft.resources.ResourceLocation dimension, int added) {
        boolean sky = dimension.equals(net.minecraft.world.level.Level.OVERWORLD.location())
                && SkyIslandDensity.isSky(server.overworld());
        long base = baseUpkeep(server,nation);
        var limits = com.ruskserver.moveearth_addtional.jobs.Administration.limits(server,nation);
        long extra = TerritoryUpkeepPolicy.calculateClaims(sky ? 1 : added,
                sky ? S2TerritoryConfig.upkeepPerSkyIsland() : S2TerritoryConfig.upkeepPerClaimChunk(),0,0);
        return new ClaimQuote(added,limits.charge(base),limits.charge(base+extra));
    }

    private static java.util.List<String> recentTransactions(EconomyLedgerSavedData ledger, UUID nationId) {
        return ledger.recent(Account.nation(nationId), 5).stream()
                .map(tx -> (Account.nation(nationId).equals(tx.to()) ? "+" : "-")
                        + tx.amount() + "  " + tx.reason())
                .toList();
    }

    public static com.ruskserver.moveearth_addtional.s2.S2NationSnapshot.Finance finance(MinecraftServer server, UUID nationId) {
        int vehicles = VehicleSavedData.get(server).count(nationId);
        long cost = TerritoryUpkeepPolicy.calculateClaims(0, 0, vehicles, S2TerritoryConfig.vehicleCoreCost());
        return new com.ruskserver.moveearth_addtional.s2.S2NationSnapshot.Finance(
                baseUpkeep(server,nationId) - cost, vehicles, cost,
                recentTransactions(EconomyLedgerSavedData.get(server), nationId));
    }

    private static long baseUpkeep(MinecraftServer server, UUID nationId) {
        TerritorySavedData territories = TerritorySavedData.get(server);
        int vehicles = VehicleSavedData.get(server).count(nationId);
        if (SkyIslandDensity.isSky(server.overworld())) {
            return TerritoryUpkeepPolicy.calculateClaims(territories.claimedSkyIslands(nationId),
                    S2TerritoryConfig.upkeepPerSkyIsland(), vehicles, S2TerritoryConfig.vehicleCoreCost())
                    + TerritoryUpkeepPolicy.calculateClaims(territories.claimedUpkeepChunksOutsideSky(nationId),
                    S2TerritoryConfig.upkeepPerClaimChunk(), 0, 0);
        }
        if (territories.usesChunkClaims())
            return TerritoryUpkeepPolicy.calculateClaims(territories.claimedUpkeepChunks(nationId),
                    S2TerritoryConfig.upkeepPerClaimChunk(), vehicles, S2TerritoryConfig.vehicleCoreCost());
        return TerritoryUpkeepPolicy.calculateConfigured(territories.controlledChunkCount(nationId),
                territories.activeOutpostCount(nationId), vehicles);
    }

    private static UpkeepPenalty penalty(NationUpkeepSavedData.AccountState state, long now) {
        return penalty(state.overdueSince(), now);
    }

    private static UpkeepPenalty penalty(long overdueSince, long now) {
        return UpkeepPenaltyPolicy.evaluate(overdueSince, now,
                S2TerritoryConfig.upkeepWeakenMillis(), S2TerritoryConfig.upkeepDisableMillis());
    }

    private static void invalidatePenalty(UUID nationId) {
        if (nationId != null) TICK_PENALTIES.remove(nationId);
    }

    private static void notifyPenaltyChange(MinecraftServer server, UUID nationId, UpkeepPenalty penalty) {
        UpkeepPenalty previous = LAST_NOTIFIED_PENALTY.put(nationId, penalty);
        if (penalty == UpkeepPenalty.CURRENT || penalty == previous) return;
        String key = "message.moveearth_addtional.upkeep.penalty." + penalty.name().toLowerCase(java.util.Locale.ROOT);
        NationNotificationService.publish(server, java.util.List.of(nationId),
                NationNotificationSavedData.EventType.UPKEEP_WARNING, null, null,
                net.minecraft.network.chat.Component.translatable(key),
                java.util.List.of(penalty.name()));
    }

    private static boolean charge(MinecraftServer server, UUID nationId, long now) {
        NationUpkeepSavedData data = NationUpkeepSavedData.get(server);
        NationUpkeepSavedData.AccountState state = data.state(nationId);
        UUID chargeId = UUID.nameUUIDFromBytes(("nation_upkeep:" + nationId + ":" + state.nextDueAt())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        EconomyLedgerSavedData.Transaction prior = EconomyLedgerSavedData.get(server).transaction(chargeId);
        if (prior != null) {
            if (!Account.nation(nationId).equals(prior.from()) || prior.to() != null
                    || !"nation_upkeep".equals(prior.reason())) {
                Moveearth_addtional.LOGGER.error("Conflicting upkeep transaction for nation {}", nationId);
                return false;
            }
            data.paymentSucceeded(nationId, now);
            invalidatePenalty(nationId);
            return true;
        }
        long amount = upkeepAmount(server, nationId);
        if (amount <= 0L) {
            data.paymentSucceeded(nationId, now);
            invalidatePenalty(nationId);
            return true;
        }
        try {
            EconomyGateway.Result withdrawal = EconomyGateway.withdraw(server, nationId, amount,
                    chargeId, "nation_upkeep");
            if (withdrawal == EconomyGateway.Result.SUCCESS) {
                data.paymentSucceeded(nationId, now);
                invalidatePenalty(nationId);
                com.ruskserver.moveearth_addtional.analytics.event.GameEvents.place(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.UPKEEP_PAID, nationId, null, null, amount,
                        null);
                return true;
            }
        } catch (RuntimeException exception) {
            Moveearth_addtional.LOGGER.warn("Nation upkeep payment failed for {}", nationId, exception);
        }
        data.paymentFailed(nationId, now);
        com.ruskserver.moveearth_addtional.analytics.event.GameEvents.place(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.UPKEEP_FAILED, nationId, null, null, amount, null);
        invalidatePenalty(nationId);
        return false;
    }
}
