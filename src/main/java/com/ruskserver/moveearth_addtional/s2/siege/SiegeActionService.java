package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.NationUpkeepService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryCoreHealthService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Server-authoritative GUI actions for peace proposals, and surrender. */
public final class SiegeActionService {
    private SiegeActionService() { }

    private record Actor(NationSavedData nations, UUID playerId, UUID nationId, boolean stale) {
        static Actor resolve(ServerPlayer player, long expectedRevision) {
            NationSavedData nations = NationSavedData.get(player.server);
            UUID id = player.getUUID();
            return new Actor(nations, id, nations.nationIdFor(id).orElse(null), expectedRevision != nations.revision());
        }

        boolean can(S2Permission permission) {
            return nationId != null && nations.can(playerId, permission);
        }
    }

    public static Result proposePeace(ServerPlayer player, UUID opponentNation, long gold,
                                      long expectedRevision) {
        Actor actor = Actor.resolve(player, expectedRevision);
        if (actor.stale()) return Result.STALE;
        if (!actor.can(S2Permission.MANAGE_DIPLOMACY)) return Result.NO_PERMISSION;
        UUID nationId = actor.nationId();
        SiegeSavedData sieges = SiegeSavedData.get(player.server);
        if (!sieges.hasConflictBetween(nationId, opponentNation)
                && PrisonerSavedData.get(player.server).countBetween(nationId, opponentNation) == 0) {
            return Result.CONFLICT_NOT_FOUND;
        }
        PeaceSavedData.ProposalResult result = PeaceSavedData.get(player.server).propose(
                nationId, opponentNation, gold, S2TerritoryConfig.peaceProposalTicks());
        if (result.status() != PeaceSavedData.Status.PROPOSED) return Result.INVALID;
        notifyNation(player, opponentNation, Component.translatable(
                "message.moveearth_addtional.peace.received", actor.nations().nation(nationId)
                        .map(NationSavedData.Nation::name).orElse("?"), gold));
        return Result.PEACE_PROPOSED;
    }

    public static Result respondPeace(ServerPlayer player, UUID proposalId, boolean accept,
                                      long expectedRevision) {
        Actor actor = Actor.resolve(player, expectedRevision);
        if (actor.stale()) return Result.STALE;
        if (!actor.can(S2Permission.MANAGE_DIPLOMACY)) return Result.NO_PERMISSION;
        UUID nationId = actor.nationId();
        PeaceSavedData peace = PeaceSavedData.get(player.server);
        PeaceSavedData.Proposal proposal = peace.proposal(proposalId).orElse(null);
        if (proposal == null || !proposal.receiverNation().equals(nationId)) {
            return Result.PROPOSAL_NOT_FOUND;
        }
        if (!accept) {
            peace.remove(proposalId);
            notifyNation(player, proposal.proposerNation(), Component.translatable(
                    "message.moveearth_addtional.peace.rejected"));
            return Result.PEACE_REJECTED;
        }
        SiegeSavedData sieges = SiegeSavedData.get(player.server);
        if (!sieges.hasConflictBetween(proposal.proposerNation(), proposal.receiverNation())
                && PrisonerSavedData.get(player.server).countBetween(
                proposal.proposerNation(), proposal.receiverNation()) == 0) {
            peace.remove(proposalId);
            return Result.CONFLICT_NOT_FOUND;
        }
        if (proposal.returnPrisoners() && !PrisonerService.canReturnAll(player.server,
                proposal.proposerNation(), proposal.receiverNation())) {
            return Result.PRISONER_DATA_INVALID;
        }
        NationUpkeepService.TransferResult transfer = NationUpkeepService.transferGold(player.server,
                proposal.proposerNation(), proposal.receiverNation(), proposal.goldCompensation(), proposalId);
        if (transfer != NationUpkeepService.TransferResult.SUCCESS) {
            return switch (transfer) {
                case PAYER_ACCOUNT_MISSING -> Result.PAYER_ACCOUNT_MISSING;
                case RECEIVER_ACCOUNT_MISSING -> Result.RECEIVER_ACCOUNT_MISSING;
                case INSUFFICIENT_FUNDS -> Result.INSUFFICIENT_FUNDS;
                default -> Result.TRANSFER_FAILED;
            };
        }
        SiegeSavedData.ConflictEndResult ended = sieges.endConflictsBetween(
                proposal.proposerNation(), proposal.receiverNation());
        SiegeLootSavedData.get(player.server).revokeBetween(
                proposal.proposerNation(), proposal.receiverNation());
        ended.active().forEach(record -> SiegeService.notifySiegeEnded(player.server,
                record.attackerNation(), record.defenderNation(), record.dimension(), record.corePos(), "peace"));
        ended.fallen().forEach(record -> SiegeService.notifySiegeEnded(player.server,
                record.attackerNation(), record.defenderNation(), record.dimension(), record.corePos(), "peace"));
        ended.restored().forEach(record -> SiegeService.notifySiegeResumed(player.server, actor.nations(), record));
        int returnedPrisoners = proposal.returnPrisoners() ? PrisonerService.returnAll(player.server,
                proposal.proposerNation(), proposal.receiverNation()) : 0;
        TerritorySavedData territories = TerritorySavedData.get(player.server);
        for (SiegeSavedData.FallenRecord fallen : ended.fallen()) {
            territories.recoverCore(fallen.coreId(), S2TerritoryConfig.siegeCounterRecoveryPercent())
                    .ifPresent(core -> TerritoryCoreHealthService.syncCore(player.server, core));
            SiegeService.syncFallVisuals(player.server, fallen);
        }
        sieges.startPeaceTruce(proposal.proposerNation(), proposal.receiverNation(),
                S2TerritoryConfig.peaceTruceTicks());
        peace.removeBetween(proposal.proposerNation(), proposal.receiverNation());
        String proposerName = actor.nations().nation(proposal.proposerNation())
                .map(NationSavedData.Nation::name).orElse("?");
        String receiverName = actor.nations().nation(proposal.receiverNation())
                .map(NationSavedData.Nation::name).orElse("?");
        player.server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.success(Component.translatable(
                "message.moveearth_addtional.peace.accepted", proposerName, receiverName,
                proposal.goldCompensation(), returnedPrisoners,
                formatTicks(S2TerritoryConfig.peaceTruceTicks()))), false);
        com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.get(player.server).append(
                com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(player.server),
                com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Type.PEACE_ESTABLISHED,
                com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Visibility.PUBLIC,
                proposal.proposerNation(), proposal.receiverNation(), proposal.id(), java.util.List.of());
        return Result.PEACE_ACCEPTED;
    }

    public static Result cancelPeace(ServerPlayer player, UUID proposalId, long expectedRevision) {
        Actor actor = Actor.resolve(player, expectedRevision);
        if (actor.stale()) return Result.STALE;
        if (!actor.can(S2Permission.MANAGE_DIPLOMACY)) return Result.NO_PERMISSION;
        UUID nationId = actor.nationId();
        PeaceSavedData peace = PeaceSavedData.get(player.server);
        PeaceSavedData.Proposal proposal = peace.proposal(proposalId).orElse(null);
        return proposal != null && proposal.proposerNation().equals(nationId) && peace.remove(proposalId)
                ? Result.PEACE_CANCELLED : Result.PROPOSAL_NOT_FOUND;
    }

    public static Result surrender(ServerPlayer player, UUID siegeId, long expectedRevision) {
        Actor actor = Actor.resolve(player, expectedRevision);
        if (actor.stale()) return Result.STALE;
        UUID nationId = actor.nationId();
        SiegeSavedData sieges = SiegeSavedData.get(player.server);
        SiegeSavedData.SiegeRecord active = sieges.activeById(siegeId).orElse(null);
        if (active != null && active.individualAttacker()
                && active.attackerNation().equals(player.getUUID())) {
            sieges.removeActive(siegeId);
            SiegeLootSavedData.get(player.server).revoke(siegeId);
            if (active.phase() == SiegeTimerPolicy.Phase.INITIAL_LOCK) {
                sieges.startRetryCooldown(active.attackerNation(), true, active.defenderNation(),
                        S2TerritoryConfig.siegeRetryCooldownTicks());
            }
            lockOutOnWithdrawal(sieges, active.attackerNation(), true, active.coreId(),
                    active.phase() == SiegeTimerPolicy.Phase.ROLLING, false);
            broadcastExit(player, active.attackerNation(), active.defenderNation(), true, true);
            SiegeService.notifySiegeEnded(player.server, active.attackerNation(), true,
                    active.defenderNation(), active.dimension(), active.corePos(), "attacker_withdrew");
            return Result.ATTACK_WITHDRAWN;
        }
        SiegeSavedData.FallenRecord fallen = sieges.fallenBySiegeId(siegeId).orElse(null);
        if (fallen != null && fallen.individualAttacker()
                && fallen.attackerNation().equals(player.getUUID())) {
            java.util.List<SiegeSavedData.SiegeRecord> resumed = sieges.withdrawFallen(fallen.coreId());
            SiegeLootSavedData.get(player.server).revoke(siegeId);
            lockOutOnWithdrawal(sieges, fallen.attackerNation(), true, fallen.coreId(), false, true);
            notifyResumed(player, resumed);
            TerritorySavedData.get(player.server).recoverCore(fallen.coreId(),
                    S2TerritoryConfig.siegeCounterRecoveryPercent())
                    .ifPresent(core -> TerritoryCoreHealthService.syncCore(player.server, core));
            SiegeService.syncFallVisuals(player.server, fallen);
            broadcastExit(player, fallen.attackerNation(), fallen.defenderNation(), true, true);
            SiegeService.notifySiegeEnded(player.server, fallen.attackerNation(), true,
                    fallen.defenderNation(), fallen.dimension(), fallen.corePos(), "attacker_withdrew");
            return Result.ATTACK_WITHDRAWN;
        }
        if (!actor.can(S2Permission.MANAGE_SIEGE)) {
            return Result.NO_PERMISSION;
        }
        if (active != null) {
            if (active.attackerNation().equals(nationId)) {
                sieges.removeActive(siegeId);
                SiegeLootSavedData.get(player.server).revoke(siegeId);
                if (active.phase() == SiegeTimerPolicy.Phase.INITIAL_LOCK) {
                    sieges.startRetryCooldown(active.attackerNation(), active.defenderNation(),
                            S2TerritoryConfig.siegeRetryCooldownTicks());
                }
                lockOutOnWithdrawal(sieges, active.attackerNation(), false, active.coreId(),
                        active.phase() == SiegeTimerPolicy.Phase.ROLLING, false);
                PeaceSavedData.get(player.server).removeBetween(active.attackerNation(), active.defenderNation());
                broadcastExit(player, active.attackerNation(), active.defenderNation(), true, false);
                SiegeService.notifySiegeEnded(player.server, active.attackerNation(), active.defenderNation(),
                        active.dimension(), active.corePos(), "attacker_withdrew");
                return Result.ATTACK_WITHDRAWN;
            }
            if (!active.defenderNation().equals(nationId)) return Result.CONFLICT_NOT_FOUND;
            // Otherwise an allied alt's siege would take the fall and withdraw it, resetting the core
            // and erasing the real attacker's siege.
            if (!SiegeFallAttributionPolicy.surrenderAllowed(active.individualAttacker(),
                    sieges.hasNationSiegeOn(active.coreId()))) {
                return Result.SURRENDER_NATION_SIEGE_ACTIVE;
            }
            TerritorySavedData territories = TerritorySavedData.get(player.server);
            TerritorySavedData.CoreRecord core = territories.coreById(active.coreId()).orElse(null);
            if (core == null) return Result.CONFLICT_NOT_FOUND;
            TerritorySavedData.CoreRecord depleted = territories.damageCore(
                    core.dimension(), core.pos(), core.health()).orElse(core);
            SiegeSavedData.FallenResult fallResult = sieges.markFallen(active, depleted);
            if (fallResult.fallen() != null) {
                territories.markCoreFallen(core.id(), false)
                        .ifPresent(value -> TerritoryCoreHealthService.syncCore(player.server, value));
                SiegeService.broadcastFall(player.server, actor.nations(), fallResult.fallen());
            }
            return Result.DEFENDER_SURRENDERED;
        }
        if (fallen == null) return Result.CONFLICT_NOT_FOUND;
        if (fallen.attackerNation().equals(nationId)) {
            java.util.List<SiegeSavedData.SiegeRecord> resumed = sieges.withdrawFallen(fallen.coreId());
            SiegeLootSavedData.get(player.server).revoke(siegeId);
            lockOutOnWithdrawal(sieges, fallen.attackerNation(), false, fallen.coreId(), false, true);
            notifyResumed(player, resumed);
            TerritorySavedData.get(player.server).recoverCore(fallen.coreId(),
                    S2TerritoryConfig.siegeCounterRecoveryPercent())
                    .ifPresent(core -> TerritoryCoreHealthService.syncCore(player.server, core));
            SiegeService.syncFallVisuals(player.server, fallen);
            broadcastExit(player, fallen.attackerNation(), fallen.defenderNation(), true, false);
            SiegeService.notifySiegeEnded(player.server, fallen.attackerNation(), fallen.defenderNation(),
                    fallen.dimension(), fallen.corePos(), "attacker_withdrew");
            return Result.ATTACK_WITHDRAWN;
        }
        if (!fallen.defenderNation().equals(nationId)) return Result.CONFLICT_NOT_FOUND;
        SiegeService.finalizeFall(player.server, actor.nations(), sieges, fallen);
        return Result.DEFENDER_SURRENDERED;
    }

    /**
     * Withdrawing after real damage is a failed siege: without the core lockout an attacker could
     * withdraw a rolling siege just before it ran out and start again at once.
     */
    private static void lockOutOnWithdrawal(SiegeSavedData sieges, UUID attackerId, boolean individual,
                                            UUID coreId, boolean rolling, boolean fallen) {
        if (!SiegeFallAttributionPolicy.withdrawalLocksCore(rolling, fallen)) return;
        sieges.startFailedCooldown(attackerId, individual, coreId);
    }

    private static void notifyResumed(ServerPlayer player, java.util.List<SiegeSavedData.SiegeRecord> resumed) {
        if (resumed == null || resumed.isEmpty()) return;
        NationSavedData nations = NationSavedData.get(player.server);
        resumed.forEach(record -> SiegeService.notifySiegeResumed(player.server, nations, record));
    }

    private static void broadcastExit(ServerPlayer player, UUID attackerId, UUID defenderId,
                                      boolean attackerWithdrew, boolean individualAttacker) {
        NationSavedData nations = NationSavedData.get(player.server);
        String attacker = SiegeService.attackerName(player.server, nations, attackerId, individualAttacker);
        String defender = nations.nation(defenderId).map(NationSavedData.Nation::name).orElse("?");
        player.server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.warning(Component.translatable(
                attackerWithdrew ? "message.moveearth_addtional.siege.attack_withdrawn"
                        : "message.moveearth_addtional.siege.defender_surrendered",
                attacker, defender)), false);
    }

    private static void notifyNation(ServerPlayer sender, UUID nationId, Component body) {
        NationSavedData.get(sender.server).nation(nationId).ifPresent(nation -> nation.members().keySet()
                .forEach(member -> {
                    ServerPlayer online = sender.server.getPlayerList().getPlayer(member);
                    if (online != null) online.sendSystemMessage(MoveEarthMessage.info(body));
                }));
    }

    private static String formatTicks(long ticks) {
        long seconds = Math.max(0L, (ticks + 19L) / 20L);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L);
    }

    public enum Result {
        PEACE_PROPOSED,
        PEACE_ACCEPTED, PEACE_REJECTED, PEACE_CANCELLED, ATTACK_WITHDRAWN,
        DEFENDER_SURRENDERED, PAYER_ACCOUNT_MISSING, RECEIVER_ACCOUNT_MISSING,
        INSUFFICIENT_FUNDS, TRANSFER_FAILED, PRISONER_DATA_INVALID, PROPOSAL_NOT_FOUND, CONFLICT_NOT_FOUND,
        SURRENDER_NATION_SIEGE_ACTIVE,  NO_PERMISSION, STALE, INVALID;

        public boolean success() {
            return switch (this) {
                case PEACE_PROPOSED, PEACE_ACCEPTED, PEACE_REJECTED,
                     PEACE_CANCELLED, ATTACK_WITHDRAWN, DEFENDER_SURRENDERED -> true;
                default -> false;
            };
        }
    }
}
