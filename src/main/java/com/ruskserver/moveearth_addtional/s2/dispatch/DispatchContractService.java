package com.ruskserver.moveearth_addtional.s2.dispatch;

import com.ruskserver.moveearth_addtional.CompatEventHandler;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.analytics.activity.PlayerActivityTracker;
import com.ruskserver.moveearth_addtional.config.DispatchConfig;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationService;
import com.ruskserver.moveearth_addtional.economy.EconomyGateway;
import com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData;
import com.ruskserver.moveearth_addtional.s2.siege.PrisonerSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeParticipationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class DispatchContractService {
    /*
     * Funded contracts by target core. Every Siege attempt asks for one, so it must not copy and scan the
     * whole contract history. Only {@link #fund} moves a contract into FUNDED (see
     * DispatchContractSavedData#funded); it drops the index, as does a different saved-data instance after
     * a world load. Leaving FUNDED needs no invalidation because candidates are re-checked on use.
     */
    private static DispatchContractSavedData fundedIndexSource;
    private static Map<UUID, List<UUID>> fundedByCore;

    private DispatchContractService() { }

    public static ActionResult create(ServerPlayer actor, UUID providerNation, UUID targetCoreId,
                                      UUID requestedOpponent,
                                      DispatchContractSavedData.Side side, Set<UUID> participants,
                                      long pricePerMinute, long maxOpenTicks, long flatFee) {
        if (!DispatchConfig.dispatchEnabled()) return ActionResult.fail("dispatch_disabled");
        NationSavedData nations = NationSavedData.get(actor.server);
        UUID employer = nations.nationIdFor(actor.getUUID()).orElse(null);
        if (employer == null || !nations.can(actor.getUUID(), S2Permission.MANAGE_SIEGE)
                || providerNation == null || providerNation.equals(employer) || side == null
                || participants == null || participants.isEmpty()) return ActionResult.fail("invalid_contract");
        TerritorySavedData.CoreRecord core = TerritorySavedData.get(actor.server).coreById(targetCoreId).orElse(null);
        if (core == null) return ActionResult.fail("target_missing");
        UUID opponent = side == DispatchContractSavedData.Side.DEFENSE ? requestedOpponent : core.nationId();
        if (side == DispatchContractSavedData.Side.DEFENSE && !core.nationId().equals(employer)
                || side == DispatchContractSavedData.Side.DEFENSE
                && (opponent == null || opponent.equals(employer))
                || side == DispatchContractSavedData.Side.OFFENSE && core.nationId().equals(employer)) {
            return ActionResult.fail("invalid_side");
        }
        if (side == DispatchContractSavedData.Side.OFFENSE
                && (SiegeSavedData.get(actor.server).isNationSettlementProtected(employer)
                || SiegeSavedData.get(actor.server).isNationSettlementProtected(providerNation))) {
            return ActionResult.fail("diplomacy_blocks");
        }
        if (nations.isAllied(employer, opponent) || nations.isAllied(providerNation, opponent)
                || SiegeSavedData.get(actor.server).isPeaceTruceActive(employer, opponent)
                || SiegeSavedData.get(actor.server).isPeaceTruceActive(providerNation, opponent)) {
            return ActionResult.fail("diplomacy_blocks");
        }
        NationSavedData.Nation provider = nations.nation(providerNation).orElse(null);
        if (provider == null || participants.stream().anyMatch(id -> !provider.members().containsKey(id))) {
            return ActionResult.fail("invalid_participants");
        }
        if (participants.stream().anyMatch(id -> DispatchContractSavedData.get(actor.server)
                .reservedForPlayer(id).isPresent())) return ActionResult.fail("participant_busy");
        long boundedTicks = Math.min(DispatchConfig.dispatchMaxOpenTicks(), Math.max(1L, maxOpenTicks));
        long maximumCost = DispatchContractPolicy.escrow(flatFee, pricePerMinute, boundedTicks, participants.size());
        if (maximumCost > 0L && !DispatchConfig.dispatchMoneyEnabled()) {
            return ActionResult.fail("dispatch_money_disabled");
        }
        DispatchContractSavedData.Contract created = DispatchContractSavedData.get(actor.server).create(
                employer, providerNation, targetCoreId, opponent, side, participants, pricePerMinute,
                boundedTicks, OpenTimeService.now(actor.server),
                flatFee);
        WarHistorySavedData.get(actor.server).append(OpenTimeService.now(actor.server),
                WarHistorySavedData.Type.DISPATCH_CREATED, WarHistorySavedData.Visibility.NATION,
                employer, providerNation, created.id(), List.of(side.name()));
        NationNotificationService.publish(actor.server, List.of(employer, providerNation),
                NationNotificationSavedData.EventType.DISPATCH_CREATED, null, null, null,
                List.of(created.id().toString(), side.name()));
        DispatchNudges.created(actor.server, created);
        return ActionResult.ok(created);
    }

    public static ActionResult approve(ServerPlayer actor, UUID contractId, long revision) {
        DispatchContractSavedData data = DispatchContractSavedData.get(actor.server);
        DispatchContractSavedData.Contract contract = data.byId(contractId).orElse(null);
        if (contract == null) return ActionResult.fail("contract_missing");
        NationSavedData nations = NationSavedData.get(actor.server);
        UUID actorNation = nations.nationIdFor(actor.getUUID()).orElse(null);
        boolean employer = contract.employerNation().equals(actorNation)
                && nations.can(actor.getUUID(), S2Permission.MANAGE_SIEGE);
        boolean provider = contract.providerNation().equals(actorNation)
                && nations.can(actor.getUUID(), S2Permission.MANAGE_DISPATCH);
        if (!employer && !provider) return ActionResult.fail("no_permission");
        DispatchContractSavedData.Contract updated = data.approve(contractId, employer, provider, revision);
        if (updated != null) DispatchNudges.progressed(actor.server, contract, updated);
        return updated == null ? ActionResult.fail("stale") : ActionResult.ok(updated);
    }

    public static ActionResult consent(ServerPlayer actor, UUID contractId, long revision, boolean accepted) {
        DispatchContractSavedData data = DispatchContractSavedData.get(actor.server);
        DispatchContractSavedData.Contract before = data.byId(contractId).orElse(null);
        DispatchContractSavedData.Contract updated = data.consent(contractId, actor.getUUID(), accepted, revision);
        if (updated != null && before != null) DispatchNudges.progressed(actor.server, before, updated);
        return updated == null ? ActionResult.fail("stale_or_not_participant") : ActionResult.ok(updated);
    }

    public static ActionResult fund(ServerPlayer actor, UUID contractId, long revision) {
        DispatchContractSavedData data = DispatchContractSavedData.get(actor.server);
        DispatchContractSavedData.Contract original = data.byId(contractId).orElse(null);
        if (original == null) return ActionResult.fail("contract_missing");
        NationSavedData nations = NationSavedData.get(actor.server);
        if (!original.employerNation().equals(nations.nationIdFor(actor.getUUID()).orElse(null))
                || !nations.can(actor.getUUID(), S2Permission.MANAGE_TREASURY)) return ActionResult.fail("no_permission");
        DispatchContractSavedData.Contract funding = data.beginFunding(contractId, revision);
        if (funding == null) return ActionResult.fail("not_ready");
        long maximum = DispatchContractPolicy.escrow(funding.flatFee(), funding.pricePerOpenMinute(),
                funding.maximumOpenTicks(), funding.participants().size());
        long own = maximum;
        UUID employerTransaction = null;
        if (own > 0L) {
            employerTransaction = UUID.nameUUIDFromBytes(("dispatch_escrow:" + funding.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            EconomyGateway.Result withdrawal = EconomyGateway.withdraw(actor.server, funding.employerNation(), own,
                    employerTransaction, "dispatch_escrow_funding");
            if (withdrawal != EconomyGateway.Result.SUCCESS) {
                if (withdrawal == EconomyGateway.Result.ERROR) {
                    data.review(funding.id(), "employer_withdrawal:" + withdrawal.name());
                } else {
                    data.fundingRejected(funding.id(), "funding_rejected:" + withdrawal.name());
                }
                return ActionResult.fail(withdrawal.name().toLowerCase(java.util.Locale.ROOT));
            }
        }
        DispatchContractSavedData.Contract funded = data.funded(funding.id(), own, employerTransaction);
        fundedByCore = null;
        if (funded != null) DispatchNudges.funded(actor.server, funded);
        return funded == null ? ActionResult.fail("funding_failed") : ActionResult.ok(funded);
    }

    private static Map<UUID, List<UUID>> fundedByCore(DispatchContractSavedData data) {
        Map<UUID, List<UUID>> index = fundedByCore;
        if (index == null || fundedIndexSource != data) {
            index = new java.util.HashMap<>();
            for (DispatchContractSavedData.Contract contract : data.all()) {
                if (contract.state() != DispatchContractSavedData.State.FUNDED) continue;
                index.computeIfAbsent(contract.targetCoreId(), ignored -> new java.util.ArrayList<>()).add(contract.id());
            }
            fundedByCore = index;
            fundedIndexSource = data;
        }
        return index;
    }

    public static void bindEligible(MinecraftServer server, SiegeSavedData.SiegeRecord siege) {
        if (!DispatchConfig.dispatchEnabled() || siege == null || siege.individualAttacker()) return;
        DispatchContractSavedData data = DispatchContractSavedData.get(server);
        List<UUID> fundedOnCore = fundedByCore(data).get(siege.coreId());
        if (fundedOnCore == null) return;
        NationSavedData nations = NationSavedData.get(server);
        DispatchContractSavedData.Contract selected = fundedOnCore.stream()
                .map(data::byId).flatMap(java.util.Optional::stream)
                .filter(contract -> contract.state() == DispatchContractSavedData.State.FUNDED
                        && contract.targetCoreId().equals(siege.coreId()))
                .filter(contract -> nations.nation(contract.providerNation()).map(provider ->
                        contract.participants().stream().allMatch(provider.members()::containsKey)).orElse(false))
                // An alliance or truce made after funding no longer lets the contract go to war.
                .filter(contract -> !nations.isAllied(contract.employerNation(), contract.opponentNation())
                        && !nations.isAllied(contract.providerNation(), contract.opponentNation())
                        && !SiegeSavedData.get(server).isPeaceTruceActive(contract.employerNation(), contract.opponentNation())
                        && !SiegeSavedData.get(server).isPeaceTruceActive(contract.providerNation(), contract.opponentNation()))
                .filter(contract -> contract.side() == DispatchContractSavedData.Side.OFFENSE
                    ? !SiegeSavedData.get(server).isNationSettlementProtected(contract.providerNation())
                    && !SiegeSavedData.get(server).isNationSettlementProtected(contract.employerNation())
                    && contract.employerNation().equals(siege.attackerNation())
                    && contract.opponentNation().equals(siege.defenderNation())
                    : contract.employerNation().equals(siege.defenderNation())
                    && contract.opponentNation().equals(siege.attackerNation()))
                .min(java.util.Comparator.comparingLong(DispatchContractSavedData.Contract::createdAt)
                        .thenComparing(DispatchContractSavedData.Contract::id)).orElse(null);
        if (selected != null) {
            DispatchContractSavedData.Contract active = data.bind(selected.id(), siege.id(), OpenTimeService.now(server));
            if (active == null) return;
            for (UUID player : active.participants()) {
                SiegeParticipationSavedData.get(server).register(player, active.providerNation(),
                        active.employerNation(), siege.id(), active.id(), active.side().name());
            }
            WarHistorySavedData.get(server).append(OpenTimeService.now(server),
                    WarHistorySavedData.Type.DISPATCH_ACTIVATED, WarHistorySavedData.Visibility.PUBLIC,
                    active.employerNation(), active.providerNation(), active.id(), List.of());
            NationNotificationService.publish(server, List.of(active.employerNation(), active.providerNation()),
                    NationNotificationSavedData.EventType.DISPATCH_ACTIVATED, null, null, null,
                    List.of(active.id().toString()));
            DispatchNudges.activated(server, active, siege);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getGameTime() % 20L != 13L) return;
        DispatchContractSavedData data = DispatchContractSavedData.get(server);
        if (!DispatchConfig.dispatchEnabled()) {
            for (DispatchContractSavedData.Contract contract : data.all()) {
                if (contract.state() == DispatchContractSavedData.State.ACTIVE
                        || contract.state() == DispatchContractSavedData.State.FUNDED
                        || contract.state() == DispatchContractSavedData.State.FUNDING) {
                    settle(server, contract.id(), "feature_disabled");
                }
            }
            return;
        }
        if (!OpenTimeService.isOpen(server)) return;
        long now = OpenTimeService.now(server);
        NationSavedData nations = NationSavedData.get(server);
        for (DispatchContractSavedData.Contract contract : data.all()) {
            // The time to get ready is its own window: tying it to the contract's length gave a 30-minute
            // contract 30 minutes from creation to battle, so one agreed the day before was always gone.
            if (contract.state() != DispatchContractSavedData.State.ACTIVE
                    && contract.state() != DispatchContractSavedData.State.SETTLING
                    && contract.state() != DispatchContractSavedData.State.COMPLETED
                    && contract.state() != DispatchContractSavedData.State.CANCELLED
                    && contract.state() != DispatchContractSavedData.State.REVIEW_REQUIRED
                    && now - contract.createdAt() >= DispatchConfig.dispatchReservationOpenTicks()) {
                if (contract.state() == DispatchContractSavedData.State.FUNDED
                        || contract.state() == DispatchContractSavedData.State.FUNDING) {
                    settle(server, contract.id(), "reservation_expired");
                } else {
                    DispatchContractSavedData.Contract finished = data.finish(
                            contract.id(), true, "approval_expired");
                    publishFinished(server, finished, true, "approval_expired", 0L);
                }
                continue;
            }
            if (contract.state() != DispatchContractSavedData.State.ACTIVE) continue;
            if (nations.nation(contract.employerNation()).isEmpty()) {
                settle(server, contract.id(), "employer_gone");
                continue;
            }
            boolean providerLeft = nations.nation(contract.providerNation()).isEmpty()
                    || contract.participants().stream().anyMatch(player -> !contract.providerNation().equals(
                    nations.nationIdFor(player).orElse(null)));
            if (providerLeft) { settle(server, contract.id(), "provider_left"); continue; }
            boolean siegeAlive = SiegeSavedData.get(server).activeById(contract.siegeId()).isPresent()
                    || SiegeSavedData.get(server).fallenBySiegeId(contract.siegeId()).isPresent();
            if (!siegeAlive) { settle(server, contract.id(), "siege_ended"); continue; }
            Map<UUID, Long> additions = new LinkedHashMap<>();
            boolean atLimit = true;
            for (UUID playerId : contract.participants()) {
                long billed = contract.billedTicks().getOrDefault(playerId, 0L);
                if (billed < contract.maximumOpenTicks()) atLimit = false;
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player != null && billable(server, player, contract) && billed < contract.maximumOpenTicks()) {
                    additions.put(playerId, 20L);
                }
            }
            if (!additions.isEmpty()) data.bill(contract.id(), additions, now);
            if (atLimit) settle(server, contract.id(), "time_limit");
        }
    }

    private static boolean billable(MinecraftServer server, ServerPlayer player,
                                    DispatchContractSavedData.Contract contract) {
        if (!player.isAlive() || player.isSpectator() || CompatEventHandler.playerDownedTicks(player) >= 0
                || PlayerActivityTracker.INSTANCE.isAfk(player.getUUID(), System.currentTimeMillis())) return false;
        PrisonerSavedData prisoners = PrisonerSavedData.get(server);
        if (prisoners.prisoner(player.getUUID()).isPresent() || prisoners.custody(player.getUUID()).isPresent()) return false;
        SiegeSavedData.SiegeRecord active = SiegeSavedData.get(server).activeById(contract.siegeId()).orElse(null);
        SiegeSavedData.FallenRecord fallen = SiegeSavedData.get(server).fallenBySiegeId(contract.siegeId()).orElse(null);
        var dimension = active != null ? active.dimension() : fallen == null ? null : fallen.dimension();
        var center = active != null ? active.corePos() : fallen == null ? null : fallen.corePos();
        if (dimension == null || center == null || !player.serverLevel().dimension().location().equals(dimension)) return false;
        double radius = DispatchConfig.dispatchBattlefieldRadius();
        return player.distanceToSqr(center.getCenter()) <= radius * radius;
    }

    public static boolean settle(MinecraftServer server, UUID contractId, String reason) {
        DispatchContractSavedData data = DispatchContractSavedData.get(server);
        DispatchContractSavedData.Contract active = data.byId(contractId).orElse(null);
        if (active == null) return false;
        DispatchContractSavedData.Contract settling = data.settling(contractId, reason);
        if (settling == null) return false;
        return completeSettlement(server, data, settling, reason);
    }

    /**
     * Staff retrying a contract stopped in review. Every payment is booked under the contract's own id, so
     * what already went through is not paid twice.
     */
    public static boolean retrySettlement(MinecraftServer server, UUID contractId) {
        DispatchContractSavedData data = DispatchContractSavedData.get(server);
        DispatchContractSavedData.Contract settling = data.retrySettling(contractId);
        if (settling == null) return false;
        // A review keeps why the contract was ending after the failure ("failure|reason"): that decides the fee.
        String reason = settling.endReason();
        return completeSettlement(server, data, settling, reason.substring(reason.indexOf('|') + 1));
    }

    /** Staff closing a contract with no money moved; they settle it by hand. */
    public static boolean forceClose(MinecraftServer server, UUID contractId) {
        DispatchContractSavedData data = DispatchContractSavedData.get(server);
        DispatchContractSavedData.Contract closed = data.forceClose(contractId, "closed_by_staff");
        if (closed == null) return false;
        SiegeParticipationSavedData.get(server).removeContract(contractId);
        publishFinished(server, closed, true, "closed_by_staff", 0L);
        return true;
    }

    private static boolean completeSettlement(MinecraftServer server, DispatchContractSavedData data,
                                              DispatchContractSavedData.Contract settling, String reason) {
        UUID contractId = settling.id();
        long timed = settling.billedTicks().values().stream()
                .mapToLong(ticks -> DispatchContractPolicy.earned(settling.pricePerOpenMinute(), ticks)).sum();
        long flat = DispatchContractPolicy.flatFeeEarned(settling.siegeId() != null, reason) ? settling.flatFee() : 0L;
        long earned = timed > Long.MAX_VALUE - flat ? Long.MAX_VALUE : timed + flat;
        earned = Math.min(earned, settling.ownEscrow());
        UUID providerPayment = UUID.nameUUIDFromBytes((contractId + ":provider_payment")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (EconomyGateway.deposit(server, settling.providerNation(), earned,
                providerPayment, "dispatch_provider_payment") != EconomyGateway.Result.SUCCESS) {
            data.review(contractId, "provider_deposit_failed|" + reason);
            return false;
        }
        long ownRefund = Math.max(0L, settling.ownEscrow() - earned);
        UUID employerRefund = UUID.nameUUIDFromBytes((contractId + ":employer_refund")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (EconomyGateway.deposit(server, settling.employerNation(), ownRefund,
                employerRefund, "dispatch_employer_refund") != EconomyGateway.Result.SUCCESS) {
            data.review(contractId, "employer_refund_failed|" + reason);
            return false;
        }
        // Only this contract's players: others hired into the same Siege fight on.
        SiegeParticipationSavedData.get(server).removeContract(contractId);
        boolean cancelled = reason != null && reason.startsWith("cancelled");
        DispatchContractSavedData.Contract finished = data.finish(contractId, cancelled, reason);
        publishFinished(server, finished, cancelled, reason, earned);
        return finished != null;
    }

    public static ActionResult cancel(ServerPlayer actor, UUID contractId, String reason) {
        DispatchContractSavedData data = DispatchContractSavedData.get(actor.server);
        DispatchContractSavedData.Contract contract = data.byId(contractId).orElse(null);
        if (contract == null) return ActionResult.fail("contract_missing");
        NationSavedData nations = NationSavedData.get(actor.server);
        UUID nation = nations.nationIdFor(actor.getUUID()).orElse(null);
        boolean employer = contract.employerNation().equals(nation) && nations.can(actor.getUUID(), S2Permission.MANAGE_SIEGE);
        boolean provider = contract.providerNation().equals(nation) && nations.can(actor.getUUID(), S2Permission.MANAGE_DISPATCH);
        if (!employer && !provider && !actor.hasPermissions(2)) return ActionResult.fail("no_permission");
        // Who called it off decides the flat fee: the employer still owes it, the provider forfeits it.
        reason = employer ? "employer" : provider ? "provider" : "admin";
        if (contract.state() == DispatchContractSavedData.State.APPROVAL_PENDING
                || contract.state() == DispatchContractSavedData.State.CONSENT_PENDING) {
            DispatchContractSavedData.Contract finished = data.finish(contractId, true, "cancelled:" + reason);
            publishFinished(actor.server, finished, true, "cancelled:" + reason, 0L);
            return finished == null ? ActionResult.fail("cannot_cancel") : ActionResult.ok(finished);
        }
        return settle(actor.server, contractId, "cancelled:" + reason)
                ? ActionResult.ok(data.byId(contractId).orElse(null)) : ActionResult.fail("settlement_failed");
    }

    public static void terminateNation(MinecraftServer server, UUID nationId) {
        DispatchContractSavedData data = DispatchContractSavedData.get(server);
        for (DispatchContractSavedData.Contract contract : data.all()) {
            if (!nationId.equals(contract.employerNation()) && !nationId.equals(contract.providerNation())) continue;
            if (contract.state() == DispatchContractSavedData.State.APPROVAL_PENDING
                    || contract.state() == DispatchContractSavedData.State.CONSENT_PENDING) {
                data.finish(contract.id(), true, "nation_disbanded");
                publishFinished(server, data.byId(contract.id()).orElse(null), true,
                        "nation_disbanded", 0L);
            } else if (contract.state() == DispatchContractSavedData.State.FUNDING
                    || contract.state() == DispatchContractSavedData.State.FUNDED
                    || contract.state() == DispatchContractSavedData.State.ACTIVE) {
                settle(server, contract.id(), "nation_disbanded");
            }
        }
    }

    private static void publishFinished(MinecraftServer server, DispatchContractSavedData.Contract finished,
                                        boolean cancelled, String reason, long earned) {
        if (finished == null) return;
        WarHistorySavedData.get(server).append(OpenTimeService.now(server),
                cancelled ? WarHistorySavedData.Type.DISPATCH_CANCELLED
                        : WarHistorySavedData.Type.DISPATCH_COMPLETED,
                WarHistorySavedData.Visibility.PUBLIC,
                finished.employerNation(), finished.providerNation(), finished.id(), List.of(reason));
        NationNotificationService.publish(server, List.of(finished.employerNation(), finished.providerNation()),
                cancelled ? NationNotificationSavedData.EventType.DISPATCH_CANCELLED
                        : NationNotificationSavedData.EventType.DISPATCH_COMPLETED, null, null, null,
                List.of(Long.toString(earned), reason));
    }

    public record ActionResult(boolean success, String detail, DispatchContractSavedData.Contract contract) {
        static ActionResult ok(DispatchContractSavedData.Contract contract) { return new ActionResult(true, "ok", contract); }
        static ActionResult fail(String detail) { return new ActionResult(false, detail, null); }
    }
}
