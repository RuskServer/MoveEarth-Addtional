package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryCoreHealthService;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementService;
import com.ruskserver.moveearth_addtional.s2.dispatch.DispatchContractService;
import com.ruskserver.moveearth_addtional.s2.dispatch.SiegeAttributionService;
import com.ruskserver.moveearth_addtional.s2.dispatch.DispatchContractSavedData;

/** Resolves destructive actions to nation/core Siege state. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SiegeService {
    private static final int MAX_RECENT_LOGS = 65_536;
    /** Last INFO line per actor, core and attempt kind: {logged game tick, attempts folded into it since}. */
    private static final Map<LogKey, long[]> RECENT_LOGS = new HashMap<>();

    private SiegeService() { }

    public static SiegeSavedData.AttemptResult recordAttack(ServerPlayer attacker, ServerLevel level,
                                                             BlockPos target, boolean effectiveDamage) {
        // A machine acting as a fake player is never a Siege attacker.
        if (com.ruskserver.moveearth_addtional.s2.combat.RealPlayers.real(attacker) == null) {
            return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
        }
        NationSavedData nations = NationSavedData.get(level.getServer());
        UUID attackerNation = SiegeAttributionService.nationForTarget(attacker, level, target);
        return recordAttack(new AttackAttribution(attackerNation, attacker.getUUID(), "player"),
                level, target, effectiveDamage);
    }

    public static SiegeSavedData.AttemptResult recordAttack(AttackAttribution attribution, ServerLevel level,
                                                             BlockPos target, boolean effectiveDamage) {
        if (attribution == null || (attribution.nationId() == null && attribution.actorId() == null)) {
            return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
        }
        TerritorySavedData.CoreRecord core = controllingCore(level, target);
        // Vehicle armour sits in plot space with no territory: no Siege, but its owner hears of the hit.
        if (core == null && effectiveDamage) com.ruskserver.moveearth_addtional.s2.vehicle.VehicleHitNotifier
                .hit(level, target, attribution);
        return recordAttackOn(attribution, level, target, effectiveDamage, core);
    }

    /** {@link #recordAttack(AttackAttribution, ServerLevel, BlockPos, boolean)} with the target's controlling core resolved. */
    private static SiegeSavedData.AttemptResult recordAttackOn(AttackAttribution attribution, ServerLevel level,
                                                               BlockPos target, boolean effectiveDamage,
                                                               TerritorySavedData.CoreRecord core) {
        if (IslandWarService.controlsLegacyStart(level, core)) {
            UUID nation = resolvedNation(attribution, level, target, core);
            var status = IslandSiegeBattle.mayAttack(level, core, nation)
                    ? SiegeSavedData.AttemptStatus.IGNORED : SiegeSavedData.AttemptStatus.START_WINDOW_CLOSED;
            return new SiegeSavedData.AttemptResult(status, null);
        }
        NationSavedData nations = NationSavedData.get(level.getServer());
        UUID attackerNation = resolvedNation(attribution, level, target, core);
        if (attribution.frozen() && attribution.contractId() != null && attackerNation == null) {
            return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
        }
        SiegeSavedData siegeData = SiegeSavedData.get(level.getServer());
        boolean continuesIndividual = core != null && siegeData.hasActiveIndividualAttack(
                attribution.actorId(), core.id());
        SiegeAttackerPolicy.Identity identity = SiegeAttackerPolicy.resolve(
                attackerNation, attribution.actorId(), continuesIndividual);
        boolean individualAttacker = identity != null && identity.individual();
        UUID attackerId = identity == null ? null : identity.id();
        if (attackerId == null || core == null || siegeData.isCoreFallen(core.id())
                || (!individualAttacker && (attackerNation.equals(core.nationId())
                || nations.isAllied(attackerNation, core.nationId())))
                || formerNationBinding(level.getServer(), attribution, attackerNation, core.nationId()) != null) {
            return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
        }
        if (newSiegeBlockReason(level.getServer(), attribution.actorId(), identity, core, siegeData) != null) {
            return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.START_WINDOW_CLOSED, null);
        }
        if (!individualAttacker) {
            // No Siege record on a nation nobody declared hostility to until the attacker confirmed it.
            if (WarConsentService.required(level.getServer(), attackerNation, false, attribution.actorId(),
                    core.nationId())) {
                WarConsentService.refuse(level.getServer(), attribution.actorId(), core.nationId());
                return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
            }
        }

        logAttempt(level, attribution, attackerId, attackerNation, core, target, effectiveDamage);
        boolean offlineDefenseAllowed = OfflineDefenseService.baseDivisor(level, core) > 1;
        boolean rollingBefore = siegeData.hasRollingSiege(core.id());
        SiegeSavedData.AttemptResult result = siegeData.registerAttempt(
                attackerId, individualAttacker, core, effectiveDamage, offlineDefenseAllowed,
                newSiegesAllowed(level.getServer()));
        if (result.status() == SiegeSavedData.AttemptStatus.START_WINDOW_CLOSED) {
            newSiegeBlockReason(level.getServer(), attribution.actorId(), identity, core, siegeData);
        }
        // Decided when real fighting starts on the core, not by whatever poked it first today.
        OfflineDefenseDaySavedData offlineDays = OfflineDefenseDaySavedData.get(level.getServer());
        long today = OfflineDefenseDaySavedData.today();
        if (OfflineDefenseDayPolicy.decides(
                result.status() == SiegeSavedData.AttemptStatus.ROLLING_STARTED,
                result.status() == SiegeSavedData.AttemptStatus.ROLLING_EXTENDED,
                rollingBefore, offlineDays.allowedOn(core.id(), today) != null)) {
            offlineDays.record(core.id(), today, offlineDefenseAllowed);
        }
        if (result.status() == SiegeSavedData.AttemptStatus.SETTLEMENT_TRUCE) {
            // Shells, bombs and charges on truce-held land do nothing, and used to do it without a word.
            long remaining = Math.max(siegeData.nationSettlementTruceRemaining(core.nationId()),
                    siegeData.coreSettlementTruceRemaining(core.id()));
            long minutes = Math.max(1L, (remaining + 1199L) / 1200L);
            notifyRefusal(level.getServer(), attribution.actorId(), RefusalKind.SETTLEMENT_TRUCE,
                    Component.translatable("message.moveearth_addtional.siege.settlement_truce_refused",
                            Component.translatable("screen.moveearth_addtional.open_time.duration",
                                    minutes / 60L, minutes % 60L)));
        }
        if (result.siege() != null) {
            DispatchContractService.bindEligible(level.getServer(), result.siege());
            ServerPlayer participant = attribution.actorId() == null ? null
                    : level.getServer().getPlayerList().getPlayer(attribution.actorId());
            if (participant != null) {
                com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(participant,
                        com.ruskserver.moveearth_addtional.advancement.ModCriteria.SIEGE_PARTICIPATED);
                if (com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace
                        .isStandingOnVehicle(level, participant)) {
                    com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(participant,
                            com.ruskserver.moveearth_addtional.advancement.ModCriteria.MOBILE_FORCE_PARTICIPATED);
                }
            }
        }
        notifyTransition(level.getServer(), nations, result);
        if (effectiveDamage && core.health() == 0 && result.siege() != null) {
            SiegeSavedData.FallenResult fallen = siegeData.markFallen(result.siege(), core);
            if (fallen.created()) {
                TerritorySavedData.get(level.getServer()).markCoreFallen(core.id(), false)
                        .ifPresent(updated -> TerritoryCoreHealthService.syncCore(level.getServer(), updated));
                broadcastFall(level.getServer(), nations, fallen.fallen());
            }
        }
        return result;
    }

    /**
     * One INFO line per actor, core and attempt kind per duplicate-log window; the attempts folded into
     * a window are counted on the next line. Every attempt is still available at DEBUG.
     */
    private static void logAttempt(ServerLevel level, AttackAttribution attribution, UUID attackerId,
                                   UUID attackerNation, TerritorySavedData.CoreRecord core, BlockPos target,
                                   boolean effectiveDamage) {
        UUID logActor = attribution.actorId() == null ? attackerId : attribution.actorId();
        Moveearth_addtional.LOGGER.debug(
                "Siege attempt: actor={} source={} attackerNation={} defenderNation={} core={} target={} effective={}",
                attribution.actorId(), attribution.source(), attackerNation, core.nationId(), core.id(), target,
                effectiveDamage);
        long gameTick = level.getServer().overworld().getGameTime();
        LogKey logKey = new LogKey(logActor, core.id(), effectiveDamage);
        long[] window = RECENT_LOGS.get(logKey);
        if (window != null && gameTick < window[0] + S2TerritoryConfig.siegeDuplicateLogTicks()) {
            window[1]++;
            return;
        }
        long folded = window == null ? 0L : window[1];
        RECENT_LOGS.put(logKey, new long[] {gameTick, 0L});
        Moveearth_addtional.LOGGER.info(
                "Siege attempt: actor={} source={} attackerNation={} defenderNation={} core={} target={} effective={} foldedSinceLast={}",
                attribution.actorId(), attribution.source(), attackerNation, core.nationId(), core.id(), target,
                effectiveDamage, folded);
    }

    private static TerritorySavedData.CoreRecord controllingCore(ServerLevel level, BlockPos target) {
        if(com.ruskserver.moveearth_addtional.plant.PlantService.at(level,target)!=null)return null;
        return TerritorySavedData.get(level.getServer())
                .controllingCore(level.getServer(), level.dimension().location(), target).orElse(null);
    }

    public static ServerPlayer attributablePlayer(Entity source) {
        if (source instanceof ServerPlayer) return com.ruskserver.moveearth_addtional.s2.combat.RealPlayers.real(source);
        Entity owner = source instanceof Projectile projectile ? projectile.getOwner()
                : source instanceof PrimedTnt tnt ? tnt.getOwner() : null;
        return com.ruskserver.moveearth_addtional.s2.combat.RealPlayers.real(owner);
    }

    public static boolean peaceTruceBlocks(ServerPlayer attacker, ServerLevel level, BlockPos target) {
        return attackBlockReason(attacker, level, target) != null;
    }

    /**
     * The same answer as {@link #peaceTruceBlocks(ServerPlayer, ServerLevel, BlockPos)} without its one side
     * effect: an attack that still needs war consent does not open the consent prompt. For read-only checks,
     * such as what to show a player merely looking at a core.
     */
    public static boolean peaceTruceBlocksQuietly(ServerPlayer attacker, ServerLevel level, BlockPos target) {
        return attackBlockReason(attacker, level, target, false) != null;
    }

    /** Why this player may not damage the target at all, or null when nothing blocks the attack. */
    public static Component attackBlockReason(ServerPlayer attacker, ServerLevel level, BlockPos target) {
        return attackBlockReason(attacker, level, target, true);
    }

    private static Component attackBlockReason(ServerPlayer attacker, ServerLevel level, BlockPos target,
                                               boolean promptConsent) {
        if (attacker == null) return null;
        // Deployers and turrets act as fake players: they may not wear down defences.
        if (com.ruskserver.moveearth_addtional.s2.combat.RealPlayers.real(attacker) == null) {
            return Component.translatable("message.moveearth_addtional.siege.machine_refused");
        }
        UUID attackerNation = SiegeAttributionService.nationForTarget(attacker, level, target);
        AttackAttribution attribution = new AttackAttribution(attackerNation, attacker.getUUID(), "player");
        if (attribution.nationId() == null && attribution.actorId() == null) return null;
        return attackBlockReasonOn(attribution, level, target, controllingCore(level, target), promptConsent);
    }

    /**
     * Why this player may not break an unreinforced block on another nation's land, or null when nothing
     * blocks it. The same gates as an attack on reinforcement, war consent included: breaking someone's
     * buildings is an act of war, so it waits for the attacker to confirm one with a nation they are not
     * already hostile to.
     */
    public static Component breakBlockReason(ServerPlayer breaker, ServerLevel level, BlockPos target) {
        if (breaker == null || com.ruskserver.moveearth_addtional.s2.combat.RealPlayers.real(breaker) == null) return null;
        UUID breakerNation = SiegeAttributionService.nationForTarget(breaker, level, target);
        AttackAttribution attribution = new AttackAttribution(breakerNation, breaker.getUUID(), "player");
        TerritorySavedData.CoreRecord core = controllingCore(level, target);
        Component standing = standingBlockReasonOn(attribution, level, target, core);
        if (standing != null) return standing;
        UUID consentNation = consentDefenderOn(attribution, level, target, core);
        return consentNation == null ? null
                : WarConsentService.refuse(level.getServer(), attribution.actorId(), consentNation);
    }

    /** Terrain attacks use the same consent gate as manual breaking, including unreinforced blocks. */
    public static boolean blocksTerrainAttack(AttackAttribution attack, ServerLevel level, BlockPos pos) {
        if (attack == null || attack.actorId() == null && attack.nationId() == null) return false;
        if(com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.blocksAttack(attack,level,pos))return true;
        var core = controllingCore(level, pos);
        if (standingBlockReasonOn(attack, level, pos, core) != null
                || terrainSettlementBlocks(attack, level, pos, core)) return true;
        if (!consentAppliesToTerrain(level, pos)) return false;
        UUID defender = consentDefenderOn(attack, level, pos, core);
        if (defender == null) return false;
        WarConsentService.refuse(level.getServer(), attack.actorId(), defender);
        return true;
    }

    private static boolean consentAppliesToTerrain(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return protectedTarget(level, pos) || TerritoryBreakPolicy.counts(state.getDestroySpeed(level, pos), state.canBeReplaced());
    }

    private static boolean terrainSettlementBlocks(AttackAttribution attack, ServerLevel level, BlockPos pos,
                                                   TerritorySavedData.CoreRecord core) {
        return core != null && OfflineDefenseService.settlementProtected(level, pos)
                && !core.nationId().equals(resolvedNation(attack, level, pos, core));
    }

    /**
     * The gate every damage path checks first. Besides a peace truce between the attacker's nation
     * and the defender, it blocks a player whose membership cooldown still binds them to a former
     * nation that has peace or an alliance with the defender, and an attacker whose failed Siege
     * locked them out of this core.
     */
    public static boolean peaceTruceBlocks(AttackAttribution attribution, ServerLevel level, BlockPos target) {
        return attackBlockReason(attribution, level, target) != null;
    }

    /**
     * The same gate as {@link #peaceTruceBlocks(AttackAttribution, ServerLevel, BlockPos)}, returning
     * the player-facing reason (peace truce, former-nation binding, or failed-siege lockout) so callers
     * can show the right text; null when nothing blocks the attack.
     */
    public static Component attackBlockReason(AttackAttribution attribution, ServerLevel level, BlockPos target) {
        if (attribution == null || attribution.nationId() == null && attribution.actorId() == null) return null;
        return attackBlockReasonOn(attribution, level, target, controllingCore(level, target), true);
    }

    private static Component attackBlockReasonOn(AttackAttribution attribution, ServerLevel level, BlockPos target,
                                                 TerritorySavedData.CoreRecord core, boolean promptConsent) {
        if(com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.blocksAttack(attribution,level,target))
            return com.ruskserver.moveearth_addtional.s2.governance.GovernanceService.text("rule_denied");
        Component standing = standingBlockReasonOn(attribution, level, target, core, promptConsent);
        if (standing != null) return standing;
        UUID consentNation = consentDefenderOn(attribution, level, target, core);
        if (consentNation == null || !protectedTarget(level, target)) return null;
        return promptConsent ? WarConsentService.refuse(level.getServer(), attribution.actorId(), consentNation)
                : WarConsentService.reason(level.getServer(), attribution.actorId(), consentNation);
    }

    /**
     * The defender nation whose first attack the actor still has to confirm ({@link WarConsentPolicy}), or null.
     * Only nation attacks on a territory core's land can open a nation Siege, so only they are asked about.
     */
    private static UUID consentDefenderOn(AttackAttribution attribution, ServerLevel level, BlockPos target,
                                          TerritorySavedData.CoreRecord core) {
        if (core == null) return null;
        UUID attackerNation = resolvedNation(attribution, level, target, core);
        if (attackerNation == null || IslandSiegeBattle.mayAttack(level, core, attackerNation)) return null;
        SiegeAttackerPolicy.Identity identity = SiegeAttackerPolicy.resolve(attackerNation, attribution.actorId(),
                SiegeSavedData.get(level.getServer()).hasActiveIndividualAttack(attribution.actorId(), core.id()));
        if (identity == null || identity.individual()) return null;
        return WarConsentService.required(level.getServer(), attackerNation, false, attribution.actorId(),
                core.nationId()) ? core.nationId() : null;
    }

    /**
     * Targets whose damage the consent gate covers here: reinforcement, territory cores and vehicle cores.
     * Unreinforced blocks open a Siege only when a player breaks them, and that path asks for consent
     * itself ({@link #breakBlockReason}); artillery and explosions on them still open none.
     */
    private static boolean protectedTarget(ServerLevel level, BlockPos target) {
        var dimension = level.dimension().location();
        return com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData.get(level)
                .get(target).isPresent()
                || TerritorySavedData.get(level.getServer()).core(dimension, target).isPresent()
                || com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData.get(level.getServer())
                .at(dimension, target).isPresent();
    }

    /** Truce, former-nation and failed-Siege gates; vehicles answer for their owning nation. */
    private static Component standingBlockReasonOn(AttackAttribution attribution, ServerLevel level,
                                                   BlockPos target, TerritorySavedData.CoreRecord core) {
        return standingBlockReasonOn(attribution, level, target, core, true);
    }

    private static Component standingBlockReasonOn(AttackAttribution attribution, ServerLevel level,
                                                   BlockPos target, TerritorySavedData.CoreRecord core,
                                                   boolean notifyAttacker) {
        if (core == null) return vehicleBlockReason(attribution, level, target,
                com.ruskserver.moveearth_addtional.s2.vehicle.VehicleProtection.vehicleAt(level, target));
        MinecraftServer server = level.getServer();
        UUID attackerNation = resolvedNation(attribution, level, target, core);
        UUID defenderNation = core.nationId();
        if (IslandWarService.controlsLegacyStart(level, core) && !defenderNation.equals(attackerNation)
                && !NationSavedData.get(server).isAllied(attackerNation, defenderNation)
                && !IslandSiegeBattle.mayAttack(level, core, attackerNation)) {
            return IslandWarService.text("trial_protected");
        }
        SiegeSavedData siegeData = SiegeSavedData.get(server);
        if (attackerNation != null && !attackerNation.equals(defenderNation)
                && siegeData.isPeaceTruceActive(attackerNation, defenderNation)) {
            String treaty=com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.get(server)
                    .nonAggressionTitle(attackerNation,defenderNation);
            return treaty==null?Component.translatable("message.moveearth_addtional.peace.truce_protected")
                    :com.ruskserver.moveearth_addtional.s2.governance.GovernanceService.text("nap_locked",treaty);
        }
        UUID formerNation = formerNationBinding(server, attribution, attackerNation, defenderNation);
        if (formerNation != null) return formerNationReason(server, attribution, formerNation);
        // Same identity recordAttack would register, so the lock matches the Siege that failed.
        if (attribution.frozen() && attribution.contractId() != null && attackerNation == null) return null;
        SiegeAttackerPolicy.Identity identity = SiegeAttackerPolicy.resolve(attackerNation, attribution.actorId(),
                siegeData.hasActiveIndividualAttack(attribution.actorId(), core.id()));
        if (identity == null || (!identity.individual() && identity.id().equals(defenderNation))) return null;
        long locked = siegeData.failedAttackBlockedUntil(identity.id(), identity.individual(), core.id());
        if (locked > 0L) {
            ServerPlayer actor = attribution.actorId() == null ? null : server.getPlayerList().getPlayer(attribution.actorId());
            boolean ja = actor == null || actor.clientInformation().language().startsWith("ja");
            String reopening = java.time.Instant.ofEpochSecond(locked).atZone(ServerSchedule.ZONE)
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            Component reason = Component.translatableWithFallback("message.moveearth_addtional.siege.failed_until_opening",
                    ja ? "このコアへの攻城失敗・撤退により、次回のサーバー開放（日本時間%s）まで再攻撃できません。"
                            : "After failing or withdrawing from a siege on this core, you cannot attack it again until the next opening (%s JST).",
                    reopening);
            if (notifyAttacker) notifyRefusal(server, attribution.actorId(), RefusalKind.FAILED_COOLDOWN, reason);
            return reason;
        }
        return newSiegeBlockReason(server, attribution.actorId(), identity, core, siegeData, notifyAttacker);
    }

    private static boolean newSiegesAllowed(MinecraftServer server) {
        return !server.isDedicatedServer() || ServerSchedule.canStartSiegeNow();
    }

    /** Gate before damage/consent and again before registration; never turns off an existing Siege. */
    private static Component newSiegeBlockReason(MinecraftServer server, UUID actor,
                                                 SiegeAttackerPolicy.Identity identity,
                                                 TerritorySavedData.CoreRecord core, SiegeSavedData sieges) {
        return newSiegeBlockReason(server, actor, identity, core, sieges, true);
    }

    private static Component newSiegeBlockReason(MinecraftServer server, UUID actor,
                                                 SiegeAttackerPolicy.Identity identity,
                                                 TerritorySavedData.CoreRecord core, SiegeSavedData sieges,
                                                 boolean notifyAttacker) {
        if (identity != null && core != null && !identity.individual()
                && !identity.id().equals(core.nationId()) && sieges.isNationSettlementProtected(identity.id())
                && !NationSavedData.get(server).isAllied(identity.id(), core.nationId())
                && !sieges.hasActiveAttack(identity.id(), false, core.nationId(), core.id())) {
            Component reason = Component.translatable("message.moveearth_addtional.siege.own_settlement_truce");
            if (notifyAttacker) notifyRefusal(server, actor, RefusalKind.SETTLEMENT_TRUCE, reason);
            return reason;
        }
        if (identity == null || core == null || newSiegesAllowed(server) || sieges.isCoreFallen(core.id())
                || sieges.hasActiveAttack(identity.id(), identity.individual(), core.nationId(), core.id())) return null;
        if (!identity.individual() && (identity.id().equals(core.nationId())
                || NationSavedData.get(server).isAllied(identity.id(), core.nationId()))) return null;
        ServerPlayer player = actor == null ? null : server.getPlayerList().getPlayer(actor);
        boolean ja = player == null || player.clientInformation().language().startsWith("ja");
        Component reason = Component.translatableWithFallback("message.moveearth_addtional.siege.start_window_closed",
                ja ? "新規Siegeの開始受付は日本時間%s:00〜%s:00です。閉鎖1時間前から次の開放までは新規開始できません。すでに始まっているSiegeは継続できます。"
                        : "New sieges may start from %s:00 to %s:00 JST. No new sieges in the last hour before closing or while closed. Existing sieges may continue.",
                ServerSchedule.OPEN_HOUR, ServerSchedule.SIEGE_START_CUTOFF_HOUR);
        if (notifyAttacker) notifyRefusal(server, actor, RefusalKind.START_WINDOW, reason);
        return reason;
    }

    /**
     * Vehicle blocks live in plot space where no territory exists, so the vehicle's owner stands in for the
     * territory's: a peace truce with it, its nation-wide rebuilding truce and a former-nation binding refuse
     * the hit exactly as they would on its land. Failed-Siege lockouts belong to territory cores only.
     */
    private static Component vehicleBlockReason(AttackAttribution attribution, ServerLevel level, BlockPos target,
                                                com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData.VehicleRecord vehicle) {
        if (vehicle == null) return null;
        MinecraftServer server = level.getServer();
        UUID defenderNation = vehicle.nationId();
        // A contract is tied to a territory core, which a vehicle has none of; the hiring nation still answers for
        // a mercenary's shots, so a truce with it protects its partner's vehicles too.
        var law=com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.combatReason(attribution,level,target,
                defenderNation,com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.Target.VEHICLE);
        if(law!=null)return law;
        UUID attackerNation = attribution.frozen() && attribution.contractId() != null
                ? attribution.nationId() : resolvedNation(attribution, level, target, null);
        if (defenderNation.equals(attackerNation)) return null;
        SiegeSavedData siegeData = SiegeSavedData.get(server);
        if (attackerNation != null && siegeData.isPeaceTruceActive(attackerNation, defenderNation)) {
            return Component.translatable("message.moveearth_addtional.vehicle.truce_protected");
        }
        if (com.ruskserver.moveearth_addtional.s2.vehicle.VehicleProtection.settlementTruceApplies(level, vehicle, target)) {
            return Component.translatable("message.moveearth_addtional.vehicle.settlement_truce");
        }
        UUID formerNation = formerNationBinding(server, attribution, attackerNation, defenderNation);
        return formerNation == null ? null : formerNationReason(server, attribution, formerNation);
    }

    private static Component formerNationReason(MinecraftServer server, AttackAttribution attribution,
                                                UUID formerNation) {
        Component reason = Component.translatable(
                "message.moveearth_addtional.siege.former_nation_bound",
                NationSavedData.get(server).nation(formerNation).map(NationSavedData.Nation::name).orElse("?"),
                com.ruskserver.moveearth_addtional.s2.nation.MembershipCooldownService.duration(
                        NationSavedData.get(server).formerNationBindingRemaining(attribution.actorId(),
                                com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(server))));
        notifyRefusal(server, attribution.actorId(), RefusalKind.FORMER_NATION, reason);
        return reason;
    }

    /**
     * The former nation that still binds a player in their membership cooldown, when that nation has
     * peace or an alliance with the defender; null when nothing binds the attack.
     */
    private static UUID formerNationBinding(MinecraftServer server, AttackAttribution attribution,
                                            UUID attackerNation, UUID defenderNation) {
        if (attribution == null || attribution.actorId() == null || defenderNation == null
                || defenderNation.equals(attackerNation)) return null;
        NationSavedData nations = NationSavedData.get(server);
        UUID formerNation = nations.cooldownFormerNation(attribution.actorId(),
                com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(server)).orElse(null);
        if (formerNation == null) return null;
        boolean blocked = com.ruskserver.moveearth_addtional.s2.nation.MembershipCooldownPolicy.formerNationBlocks(
                formerNation, defenderNation, nations.isAllied(formerNation, defenderNation),
                SiegeSavedData.get(server).isPeaceTruceActive(formerNation, defenderNation));
        return blocked ? formerNation : null;
    }

    private static void notifyRefusal(MinecraftServer server, UUID actorId, RefusalKind kind, Component body) {
        if (actorId == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(actorId);
        if (player == null) return;
        long now = server.overworld().getGameTime();
        RefusalKey key = new RefusalKey(actorId, kind);
        Long previous = LAST_REFUSALS.get(key);
        if (previous != null && now - previous < REFUSAL_NOTICE_TICKS) return;
        LAST_REFUSALS.put(key, now);
        player.sendSystemMessage(MoveEarthMessage.warning(body));
    }

    private static final long REFUSAL_NOTICE_TICKS = 100L;
    private static final Map<RefusalKey, Long> LAST_REFUSALS = new HashMap<>();

    private enum RefusalKind { FORMER_NATION, FAILED_COOLDOWN, SETTLEMENT_TRUCE, START_WINDOW }

    private record RefusalKey(UUID actorId, RefusalKind kind) { }

    private static UUID resolvedNation(AttackAttribution attribution, ServerLevel level, BlockPos target,
                                       TerritorySavedData.CoreRecord core) {
        if (attribution.frozen()) {
            if (attribution.contractId() == null) return attribution.nationId();
            DispatchContractSavedData.Contract contract = DispatchContractSavedData.get(level.getServer())
                    .byId(attribution.contractId()).orElse(null);
            // A shot still in the air when the contract ended no longer fights for the employer.
            return contract != null && core != null && contract.targetCoreId().equals(core.id())
                    && contract.state() == DispatchContractSavedData.State.ACTIVE
                    && attribution.siegeId() != null && attribution.siegeId().equals(contract.siegeId())
                    ? attribution.nationId() : null;
        }
        return attribution.actorId() == null ? attribution.nationId()
                : SiegeAttributionService.combatNationForTarget(level.getServer(), attribution.actorId(), level, target)
                .orElse(attribution.nationId());
    }

    public record AttackAttribution(UUID nationId, UUID actorId, String source,
                                    UUID contractId, UUID siegeId, boolean frozen) {
        public AttackAttribution(UUID nationId, UUID actorId, String source) {
            this(nationId, actorId, source, null, null, false);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().overworld().getGameTime() % 20L != 7L) return;
        if (event.getServer().isDedicatedServer() && !ServerSchedule.isOpenNow()) return;
        long now = event.getServer().overworld().getGameTime();
        long retention = Math.max(20L, S2TerritoryConfig.siegeDuplicateLogTicks() * 4L);
        RECENT_LOGS.entrySet().removeIf(entry -> now - entry.getValue()[0] > retention);
        if (RECENT_LOGS.size() > MAX_RECENT_LOGS) RECENT_LOGS.clear();
        SiegeSavedData siegeData = SiegeSavedData.get(event.getServer());
        SiegeSavedData.TickResult result = siegeData.advance(20L,
                siege -> SiegePresence.contested(event.getServer(), siege));
        PeaceSavedData.get(event.getServer()).advance(20L);
        NationSavedData nations = NationSavedData.get(event.getServer());
        result.initialExpired().forEach(siege -> notifyParties(event.getServer(), nations, siege,
                Component.translatable("message.moveearth_addtional.siege.initial_expired")));
        result.rollingExpired().forEach(siege -> notifyParties(event.getServer(), nations, siege,
                Component.translatable("message.moveearth_addtional.siege.ended")));
        result.rollingExpired().forEach(siege -> publishSiege(event.getServer(), siege,
                NationNotificationSavedData.EventType.SIEGE_ENDED, "timer_expired"));
        SiegeSavedData.FallenTickResult fallen = siegeData.advanceFallen(
                20L, record -> counterPresence(event.getServer(), nations, record));
        fallen.counterStarted().forEach(record -> publishFallen(event.getServer(), record,
                NationNotificationSavedData.EventType.COUNTEROFFENSIVE_STARTED, "defender_present"));
        fallen.counterFailed().forEach(record -> publishFallen(event.getServer(), record,
                NationNotificationSavedData.EventType.COUNTEROFFENSIVE_FAILED, "progress_lost"));
        fallen.stageChanged().forEach(record -> {
            notifyFallenParties(event.getServer(), nations, record,
                    Component.translatable("message.moveearth_addtional.siege.fall_stage." + record.stage()));
            syncFallVisuals(event.getServer(), record);
        });
        fallen.recovered().forEach(record -> {
            SiegeLootSavedData.get(event.getServer()).revoke(record.siegeId());
            recordWar(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.COUNTER_CAPTURED, record.defenderNation(), record.dimension(), record.corePos(),
                    record.radius(), warDetail(record.attackerNation(), record.individualAttacker(),
                            "core=" + record.coreType()));
            TerritorySavedData.get(event.getServer())
                .recoverCore(record.coreId(), S2TerritoryConfig.siegeCounterRecoveryPercent())
                .ifPresent(core -> {
                    TerritoryCoreHealthService.syncCore(event.getServer(), core);
                    syncFallVisuals(event.getServer(), record);
                    notifyFallenParties(event.getServer(), nations, record,
                            Component.translatable("message.moveearth_addtional.siege.counter_success",
                                    S2TerritoryConfig.siegeCounterRecoveryPercent()));
                    publishFallen(event.getServer(), record,
                            NationNotificationSavedData.EventType.COUNTEROFFENSIVE_SUCCEEDED,
                            Double.toString(S2TerritoryConfig.siegeCounterRecoveryPercent()));
                    publishFallen(event.getServer(), record,
                            NationNotificationSavedData.EventType.SIEGE_ENDED, "counteroffensive_success");
                    com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.get(event.getServer()).append(
                            com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(event.getServer()),
                            com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Type.COUNTEROFFENSIVE_SUCCEEDED,
                            com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Visibility.PUBLIC,
                            record.defenderNation(), record.individualAttacker() ? null : record.attackerNation(),
                            record.siegeId(), java.util.List.of());
                });
        });
        fallen.finalized().forEach(record -> {
            if (record.captureTicks() > 0L) publishFallen(event.getServer(), record,
                    NationNotificationSavedData.EventType.COUNTEROFFENSIVE_FAILED, "settlement_timer_expired");
            finalizeFall(event.getServer(), nations, siegeData, record);
        });
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RECENT_LOGS.clear();
        LAST_REFUSALS.clear();
    }

    private static void notifyTransition(MinecraftServer server, NationSavedData nations,
                                         SiegeSavedData.AttemptResult result) {
        if (result.siege() == null) return;
        SiegeSavedData.SiegeRecord siege = result.siege();
        if(result.status()==SiegeSavedData.AttemptStatus.INITIAL_STARTED||result.status()==SiegeSavedData.AttemptStatus.ROLLING_STARTED)
            com.ruskserver.moveearth_addtional.s2.governance.PactService.alert(server,siege);
        java.util.List<UUID> parties = notificationParties(siege.attackerNation(),
                siege.individualAttacker(), siege.defenderNation());
        if (result.status() == SiegeSavedData.AttemptStatus.INITIAL_STARTED) {
            recordWar(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.SIEGE_INITIAL, siege.defenderNation(), siege.dimension(), siege.corePos(), 0L,
                    warDetail(siege.attackerNation(), siege.individualAttacker(), null));
            String remaining = formatTicks(S2TerritoryConfig.siegeInitialLockTicks());
            // Since v3.6 a Siege on broken blocks opens here and may never roll, so Discord hears of it now.
            java.util.List<String> external = java.util.List.of(
                    attackerName(server, nations, siege.attackerNation(), siege.individualAttacker()),
                    nations.nation(siege.defenderNation()).map(NationSavedData.Nation::name).orElse("?"),
                    remaining);
            // Each side reads the lock from where it stands: the attacker hit enemy land,
            // the defender's own land was hit.
            Component attackerBody = Component.translatable(
                    "message.moveearth_addtional.siege.initial_started", remaining);
            Component defenderBody = Component.translatable(
                    "message.moveearth_addtional.siege.initial_started.defender", remaining,
                    siege.corePos().getX(), siege.corePos().getY(), siege.corePos().getZ());
            if (siege.individualAttacker()) {
                ServerPlayer attacker = server.getPlayerList().getPlayer(siege.attackerNation());
                if (attacker != null) attacker.sendSystemMessage(MoveEarthMessage.warning(attackerBody));
            } else {
                NationNotificationService.publish(server, java.util.List.of(siege.attackerNation()),
                        NationNotificationSavedData.EventType.SIEGE_INITIAL_STARTED,
                        siege.dimension(), siege.corePos(), attackerBody, external);
            }
            NationNotificationService.publish(server, java.util.List.of(siege.defenderNation()),
                    NationNotificationSavedData.EventType.SIEGE_INITIAL_STARTED,
                    siege.dimension(), siege.corePos(), defenderBody, external);
        } else if (result.status() == SiegeSavedData.AttemptStatus.ROLLING_STARTED) {
            recordWar(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.SIEGE_ROLLING, siege.defenderNation(), siege.dimension(), siege.corePos(), 0L,
                    warDetail(siege.attackerNation(), siege.individualAttacker(), null));
            NationSavedData.Nation defender = nations.nation(siege.defenderNation()).orElse(null);
            String attackerName = attackerName(server, nations, siege.attackerNation(), siege.individualAttacker());
            String defenderName = defender == null ? "?" : defender.name();
            Component body = Component.translatable(
                    "message.moveearth_addtional.siege.rolling_started", attackerName, defenderName,
                    siege.corePos().getX(), siege.corePos().getY(), siege.corePos().getZ());
            server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.warning(body), false);
            NationNotificationService.publish(server, parties,
                    NationNotificationSavedData.EventType.SIEGE_STARTED,
                    siege.dimension(), siege.corePos(), null,
                    java.util.List.of(attackerName, defenderName));
            com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.get(server).append(
                    com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(server),
                    com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Type.SIEGE_STARTED,
                    com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Visibility.PUBLIC,
                    siege.defenderNation(), siege.individualAttacker() ? null : siege.attackerNation(),
                    siege.id(), java.util.List.of());
        }
    }

    private static void notifyParties(MinecraftServer server, NationSavedData nations,
                                      SiegeSavedData.SiegeRecord siege, Component body) {
        if (siege.individualAttacker()) {
            ServerPlayer attacker = server.getPlayerList().getPlayer(siege.attackerNation());
            if (attacker != null) attacker.sendSystemMessage(MoveEarthMessage.warning(body));
        }
        for (UUID nationId : notificationParties(siege.attackerNation(),
                siege.individualAttacker(), siege.defenderNation())) {
            NationSavedData.Nation nation = nations.nation(nationId).orElse(null);
            if (nation == null) continue;
            for (UUID memberId : nation.members().keySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(memberId);
                if (player != null) player.sendSystemMessage(MoveEarthMessage.warning(body));
            }
        }
    }

    /** A siege held behind another attacker's fall is running again because that fall was withdrawn. */
    static void notifySiegeResumed(MinecraftServer server, NationSavedData nations,
                                   SiegeSavedData.SiegeRecord siege) {
        String defender = nations.nation(siege.defenderNation()).map(NationSavedData.Nation::name).orElse("?");
        notifyParties(server, nations, siege, Component.translatable("message.moveearth_addtional.siege.resumed",
                attackerName(server, nations, siege.attackerNation(), siege.individualAttacker()), defender,
                siege.corePos().getX(), siege.corePos().getY(), siege.corePos().getZ()));
    }

    private static SiegeFallPolicy.Presence counterPresence(MinecraftServer server, NationSavedData nations,
                                                             SiegeSavedData.FallenRecord record) {
        ServerLevel level = server.getLevel(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION, record.dimension()));
        if (level == null) return SiegeFallPolicy.Presence.EMPTY_OR_ATTACKER;
        double radiusSquared = Math.pow(S2TerritoryConfig.siegeCounterRadiusBlocks(), 2.0D);
        boolean defender = false;
        boolean attacker = false;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()
                    || com.ruskserver.moveearth_addtional.CompatEventHandler.isPlayerDown(player)
                    || PrisonerService.isRestrained(player)
                    || player.distanceToSqr(record.corePos().getCenter()) > radiusSquared) continue;
            UUID nation = nations.nationIdFor(player.getUUID()).orElse(null);
            if (record.defenderNation().equals(nation)) defender = true;
            else if (record.individualAttacker()
                    ? record.attackerNation().equals(player.getUUID())
                    : record.attackerNation().equals(nation)) attacker = true;
            SiegeParticipationSavedData.Participation participation = SiegeParticipationSavedData.get(server)
                    .forPlayer(player.getUUID()).filter(value -> value.siegeId().equals(record.siegeId()))
                    .orElse(null);
            if (participation != null && !record.individualAttacker()
                    && record.attackerNation().equals(participation.combatNation())) {
                attacker = true;
            }
        }
        return SiegeFallPolicy.presence(defender, attacker);
    }

    static void broadcastFall(MinecraftServer server, NationSavedData nations,
                                      SiegeSavedData.FallenRecord fallen) {
        NationSavedData.Nation defender = nations.nation(fallen.defenderNation()).orElse(null);
        recordWar(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.CORE_FALLEN, fallen.defenderNation(), fallen.dimension(), fallen.corePos(),
                fallen.radius(), warDetail(fallen.attackerNation(), fallen.individualAttacker(),
                        "core=" + fallen.coreType()));
        server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.warning(Component.translatable(
                "message.moveearth_addtional.siege.core_fallen",
                defender == null ? "?" : defender.name(),
                attackerName(server, nations, fallen.attackerNation(), fallen.individualAttacker()),
                fallen.corePos().getX(), fallen.corePos().getY(), fallen.corePos().getZ())), false);
        publishFallen(server, fallen, NationNotificationSavedData.EventType.CORE_FALLEN,
                defender == null ? "?" : defender.name());
        // The fall is not final yet; tell the defenders how to take the core back.
        Component counter = Component.translatable("message.moveearth_addtional.siege.counteroffensive_hint",
                S2TerritoryConfig.siegeCounterRadiusBlocks(),
                formatTicks(S2TerritoryConfig.siegeCounterCaptureTicks()),
                fallen.corePos().getX(), fallen.corePos().getY(), fallen.corePos().getZ());
        for (ServerPlayer member : server.getPlayerList().getPlayers()) {
            if (nations.nationIdFor(member.getUUID()).filter(fallen.defenderNation()::equals).isPresent()) {
                member.sendSystemMessage(MoveEarthMessage.info(counter));
            }
        }
        com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.get(server).append(
                com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(server),
                com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Type.CORE_FALLEN,
                com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData.Visibility.PUBLIC,
                fallen.defenderNation(), fallen.individualAttacker() ? null : fallen.attackerNation(),
                fallen.siegeId(), java.util.List.of());
    }

    private static void notifyFallenParties(MinecraftServer server, NationSavedData nations,
                                            SiegeSavedData.FallenRecord fallen, Component body) {
        if (fallen.individualAttacker()) {
            ServerPlayer attacker = server.getPlayerList().getPlayer(fallen.attackerNation());
            if (attacker != null) attacker.sendSystemMessage(MoveEarthMessage.warning(body));
        }
        for (UUID nationId : notificationParties(fallen.attackerNation(),
                fallen.individualAttacker(), fallen.defenderNation())) {
            NationSavedData.Nation nation = nations.nation(nationId).orElse(null);
            if (nation == null) continue;
            for (UUID memberId : nation.members().keySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(memberId);
                if (player != null) player.sendSystemMessage(MoveEarthMessage.warning(body));
            }
        }
    }

    static void syncFallVisuals(MinecraftServer server, SiegeSavedData.FallenRecord record) {
        ServerLevel level = server.getLevel(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION, record.dimension()));
        if (level == null) return;
        for (ServerPlayer player : level.players()) ReinforcementService.sendScan(player,
                ReinforcementService.SCAN_RADIUS);
    }

    static void finalizeFall(MinecraftServer server, NationSavedData nations,
                                     SiegeSavedData siegeData, SiegeSavedData.FallenRecord record) {
        TerritorySavedData territories = TerritorySavedData.get(server);
        SiegeLootSavedData.get(server).open(record,
                com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(server));
        territories.markCoreFallen(record.coreId(), true);
        TerritorySavedData.SettlementResult settlement = territories.settleFallenCore(
                record.coreId(), record.individualAttacker() ? null : record.attackerNation(),
                S2TerritoryConfig.siegeSettlementRecoveryPercent()).orElse(null);
        if (settlement == null) {
            // Do not retain an unresolvable finalized record forever (for example after admin repair).
            siegeData.resolveFallen(record,
                    record.coreType() == TerritorySavedData.CoreType.CAPITAL,
                    S2TerritoryConfig.siegeSettlementTruceTicks());
            syncFallVisuals(server, record);
            return;
        }
        boolean capital = settlement.outcome()
                == com.ruskserver.moveearth_addtional.s2.territory.TerritoryFallSettlementPolicy.Outcome.CAPITAL_REBUILDING;
        siegeData.resolveFallen(record, capital, S2TerritoryConfig.siegeSettlementTruceTicks());
        recordWar(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.FALL_SETTLED, record.defenderNation(), record.dimension(), record.corePos(),
                settlement.core().radius(), warDetail(record.attackerNation(), record.individualAttacker(),
                        "core=" + record.coreType() + ";outcome=" + settlement.outcome()));
        TerritoryCoreHealthService.syncCore(server, settlement.core());
        syncFallVisuals(server, record);

        NationSavedData.Nation defender = nations.nation(record.defenderNation()).orElse(null);
        String attackerName = attackerName(server, nations, record.attackerNation(), record.individualAttacker());
        String defenderName = defender == null ? "?" : defender.name();
        Component body = switch (settlement.outcome()) {
            case CAPITAL_REBUILDING -> Component.translatable(
                    "message.moveearth_addtional.siege.capital_rebuilding", defenderName,
                    formatTicks(S2TerritoryConfig.siegeSettlementTruceTicks()));
            case OUTPOST_OCCUPIED -> Component.translatable(
                    "message.moveearth_addtional.siege.outpost_occupied", defenderName, attackerName,
                    settlement.core().radius(), record.corePos().getX(), record.corePos().getY(),
                    record.corePos().getZ(), formatTicks(S2TerritoryConfig.siegeSettlementTruceTicks()));
            case OUTPOST_NEUTRALIZED -> Component.translatable(
                    "message.moveearth_addtional.siege.outpost_neutralized", defenderName,
                    record.corePos().getX(), record.corePos().getY(), record.corePos().getZ());
        };
        server.getPlayerList().broadcastSystemMessage(MoveEarthMessage.warning(body), false);
        java.util.List<UUID> parties = notificationParties(record.attackerNation(),
                record.individualAttacker(), record.defenderNation());
        NationNotificationService.publish(server, parties,
                NationNotificationSavedData.EventType.SIEGE_ENDED,
                record.dimension(), record.corePos(), null, java.util.List.of("settled"));
        if (!record.individualAttacker() && settlement.outcome()
                == com.ruskserver.moveearth_addtional.s2.territory.TerritoryFallSettlementPolicy.Outcome.OUTPOST_OCCUPIED) {
            NationNotificationService.publish(server, java.util.List.of(record.attackerNation()),
                    NationNotificationSavedData.EventType.TERRITORY_OCCUPIED,
                    record.dimension(), record.corePos(), null,
                    java.util.List.of(defenderName, attackerName));
            NationNotificationService.publish(server, java.util.List.of(record.defenderNation()),
                    NationNotificationSavedData.EventType.TERRITORY_LOST,
                    record.dimension(), record.corePos(), null,
                    java.util.List.of(attackerName));
        } else if (settlement.outcome()
                == com.ruskserver.moveearth_addtional.s2.territory.TerritoryFallSettlementPolicy.Outcome.OUTPOST_NEUTRALIZED) {
            NationNotificationService.publish(server, java.util.List.of(record.defenderNation()),
                    NationNotificationSavedData.EventType.TERRITORY_LOST,
                    record.dimension(), record.corePos(), null,
                    java.util.List.of("neutralized"));
        }
    }

    /** War events are filed under the defending nation; the attacker goes in the detail. */
    private static void recordWar(com.ruskserver.moveearth_addtional.analytics.event.GameEventType type, UUID defender, net.minecraft.resources.ResourceLocation dimension,
                                  BlockPos pos, long value, String detail) {
        com.ruskserver.moveearth_addtional.analytics.event.GameEvents.place(type, defender, dimension, pos, value, detail);
    }

    private static String warDetail(UUID attacker, boolean individual, String extra) {
        String detail = "attacker=" + attacker + (individual ? ";individual=true" : "");
        return extra == null ? detail : detail + ";" + extra;
    }

    static void notifySiegeEnded(MinecraftServer server, UUID attacker, UUID defender,
                                 net.minecraft.resources.ResourceLocation dimension,
                                 BlockPos pos, String reason) {
        notifySiegeEnded(server, attacker, false, defender, dimension, pos, reason);
    }

    static void notifySiegeEnded(MinecraftServer server, UUID attacker, boolean individualAttacker,
                                 UUID defender, net.minecraft.resources.ResourceLocation dimension,
                                 BlockPos pos, String reason) {
        NationNotificationService.publish(server, notificationParties(attacker, individualAttacker, defender),
                NationNotificationSavedData.EventType.SIEGE_ENDED, dimension, pos, null,
                java.util.List.of(reason));
        if ("attacker_withdrew".equals(reason)) {
            NationSavedData nations = NationSavedData.get(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (nations.nationIdFor(player.getUUID()).filter(defender::equals).isPresent()
                        && SiegeActivityTracker.activeRecently(player)) {
                    com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                            com.ruskserver.moveearth_addtional.advancement.ModCriteria.TERRITORY_DEFENDED);
                }
            }
        }
    }

    private static void publishSiege(MinecraftServer server, SiegeSavedData.SiegeRecord siege,
                                     NationNotificationSavedData.EventType type, String detail) {
        NationNotificationService.publish(server,
                notificationParties(siege.attackerNation(), siege.individualAttacker(), siege.defenderNation()), type,
                siege.dimension(), siege.corePos(), null, java.util.List.of(detail));
    }

    private static void publishFallen(MinecraftServer server, SiegeSavedData.FallenRecord record,
                                      NationNotificationSavedData.EventType type, String detail) {
        NationNotificationService.publish(server,
                notificationParties(record.attackerNation(), record.individualAttacker(), record.defenderNation()), type,
                record.dimension(), record.corePos(), null, java.util.List.of(detail));
    }

    private static String formatTicks(long ticks) {
        long seconds = Math.max(0L, (ticks + 19L) / 20L);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L);
    }

    public static String attackerName(MinecraftServer server, NationSavedData nations, UUID attackerId,
                               boolean individualAttacker) {
        if (!individualAttacker) return nations.nation(attackerId).map(NationSavedData.Nation::name).orElse("?");
        ServerPlayer online = server.getPlayerList().getPlayer(attackerId);
        if (online != null) return online.getGameProfile().getName();
        return server.getProfileCache() == null ? attackerId.toString().substring(0, 8)
                : server.getProfileCache().get(attackerId).map(profile -> profile.getName())
                .orElse(attackerId.toString().substring(0, 8));
    }

    private static java.util.List<UUID> notificationParties(UUID attackerId, boolean individualAttacker,
                                                             UUID defenderNation) {
        return individualAttacker ? java.util.List.of(defenderNation)
                : java.util.List.of(attackerId, defenderNation);
    }

    private record LogKey(UUID actor, UUID core, boolean effective) { }

    /**
     * The Siege gate and attempt bookkeeping for one explosion or impact, which may touch hundreds of
     * blocks under the same attribution.
     *
     * <p>Answers match calling {@link #peaceTruceBlocks(AttackAttribution, ServerLevel, BlockPos)} and
     * {@link #recordAttack(AttackAttribution, ServerLevel, BlockPos, boolean)} per block, in the same order:
     * <ul>
     *   <li>The gate only depends on the target's controlling core, so it is decided once per core.</li>
     *   <li>A repeated attempt of the same kind on a core already recorded in this batch changes no Siege
     *       state (same timer, same status transitions, wall baseline already taken), so it is not
     *       registered again. The one effect a repeat still has, binding a further funded dispatch
     *       contract to the live Siege, is replayed.</li>
     *   <li>Core damage can make a core fall, which changes both answers; {@link #recordCoreHit} records
     *       that hit unbatched and starts the batch afresh.</li>
     * </ul>
     */
    public static final class AttackBatch {
        private final AttackAttribution attribution;
        private final ServerLevel level;
        private final boolean attributed;
        private final Map<UUID, Boolean> blockedByCore = new HashMap<>();
        private final Map<UUID, Boolean> blockedByVehicle = new HashMap<>();
        private final Map<UUID, java.util.Optional<UUID>> consentByCore = new HashMap<>();
        private final java.util.Set<UUID> prompted = new java.util.HashSet<>();
        private final Map<UUID, CoreAttempts> attemptsByCore = new HashMap<>();

        public AttackBatch(AttackAttribution attribution, ServerLevel level) {
            this.attribution = attribution;
            this.level = level;
            this.attributed = attribution != null && (attribution.nationId() != null || attribution.actorId() != null);
        }

        public AttackAttribution attribution() { return attribution; }

        /** Same answer as {@link SiegeService#peaceTruceBlocks(AttackAttribution, ServerLevel, BlockPos)}. */
        public boolean truceBlocks(BlockPos target) {
            return blocks(target, false);
        }

        public boolean terrainBlocks(BlockPos target) {
            return blocks(target, true);
        }

        private boolean blocks(BlockPos target, boolean ordinaryTerrain) {
            if (!attributed) return false;
            if(com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess.blocksAttack(attribution,level,target))return true;
            TerritorySavedData.CoreRecord core = controllingCore(level, target);
            if (core == null) {
                var vehicle = com.ruskserver.moveearth_addtional.s2.vehicle.VehicleProtection.vehicleAt(level, target);
                if (vehicle == null) return false;
                return blockedByVehicle.computeIfAbsent(vehicle.id(),
                        ignored -> vehicleBlockReason(attribution, level, target, vehicle) != null);
            }
            Boolean cached = blockedByCore.get(core.id());
            if (cached == null) {
                cached = standingBlockReasonOn(attribution, level, target, core) != null;
                blockedByCore.put(core.id(), cached);
            }
            if (cached) return true;
            if (ordinaryTerrain && terrainSettlementBlocks(attribution, level, target, core)) return true;
            // Consent is decided once per core. Manual breaking and artillery also check ordinary terrain.
            UUID consentNation = consentByCore.computeIfAbsent(core.id(), ignored -> java.util.Optional.ofNullable(
                    consentDefenderOn(attribution, level, target, core))).orElse(null);
            if (consentNation == null || !(ordinaryTerrain ? consentAppliesToTerrain(level, target)
                    : protectedTarget(level, target))) return false;
            if (prompted.add(core.id())) WarConsentService.refuse(level.getServer(), attribution.actorId(), consentNation);
            return true;
        }

        /** Same effect as {@link SiegeService#recordAttack(AttackAttribution, ServerLevel, BlockPos, boolean)}. */
        public SiegeSavedData.AttemptResult record(BlockPos target, boolean effectiveDamage) {
            if (!attributed) return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
            TerritorySavedData.CoreRecord core = controllingCore(level, target);
            if (core == null) {
                if (effectiveDamage) com.ruskserver.moveearth_addtional.s2.vehicle.VehicleHitNotifier
                        .hit(level, target, attribution);
                return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
            }
            CoreAttempts attempts = attemptsByCore.computeIfAbsent(core.id(), ignored -> new CoreAttempts());
            if (SiegeBatchPolicy.repeats(attempts.attempted, attempts.effective, effectiveDamage)) {
                return attempts.replay(level, effectiveDamage);
            }
            SiegeSavedData.AttemptResult result = recordAttackOn(attribution, level, target, effectiveDamage, core);
            attempts.remember(result, effectiveDamage);
            return result;
        }

        /** Records an effective hit on a core itself, which may make it fall, and starts the batch afresh. */
        public SiegeSavedData.AttemptResult recordCoreHit(BlockPos corePos) {
            SiegeSavedData.AttemptResult result = recordAttack(attribution, level, corePos, true);
            coreStateChanged();
            return result;
        }

        /** Forgets every cached answer; call after anything changed a core's health or state. */
        public void coreStateChanged() {
            blockedByCore.clear();
            consentByCore.clear();
            attemptsByCore.clear();
        }

        private static final class CoreAttempts {
            private boolean attempted;
            private boolean effective;
            private SiegeSavedData.SiegeRecord siege;
            private SiegeSavedData.AttemptResult refusal;

            private void remember(SiegeSavedData.AttemptResult result, boolean effectiveDamage) {
                if (effectiveDamage) effective = true;
                else attempted = true;
                if (result.siege() != null) siege = result.siege();
                else refusal = result;
            }

            private SiegeSavedData.AttemptResult replay(ServerLevel level, boolean effectiveDamage) {
                // A refusal must remain a refusal for later blocks in the same blast; otherwise
                // the final start-window check was silently changed to IGNORED after the first block.
                if (siege == null && refusal != null) return refusal;
                SiegeSavedData.SiegeRecord live = siege == null ? null
                        : SiegeSavedData.get(level.getServer()).activeById(siege.id()).orElse(null);
                if (live == null) return new SiegeSavedData.AttemptResult(SiegeSavedData.AttemptStatus.IGNORED, null);
                DispatchContractService.bindEligible(level.getServer(), live);
                return new SiegeSavedData.AttemptResult(effectiveDamage
                        ? SiegeSavedData.AttemptStatus.ROLLING_EXTENDED
                        : SiegeSavedData.AttemptStatus.ACTIVE_UNCHANGED, live);
            }
        }
    }
}
