package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.Account;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.Target;
import com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.s2.siege.IslandWarState.Stage;

/** Schedules and settles a Siege against one normal sky island. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class IslandWarService {
    private IslandWarService() {}

    public enum Action { LIST, QUOTE, CLAIM, NOTICE, START }

    public static boolean controlsLegacyStart(ServerLevel level, TerritorySavedData.CoreRecord core) {
        return core != null && core.type() == TerritorySavedData.CoreType.OUTPOST
                && EconomyLedgerSavedData.get(level.getServer()).islandWars().reservesCore(core.id());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % 20 == 0 && SkyIslandDensity.isSky(server.overworld())) advance(server, ZonedDateTime.now(ServerSchedule.ZONE));
    }

    private static void advance(MinecraftServer server, ZonedDateTime now) {
        var ledger = EconomyLedgerSavedData.get(server);
        var state = ledger.islandWars();
        boolean open = ServerSchedule.isOpenHour(now.getHour());
        if (state.observeOpening(now.toLocalDate(), open)) {
            for (UUID nation : NationSavedData.get(server).nations().keySet()) {
                state.setInfluence(nation, state.influence(nation) + 5);
            }
            ledger.setDirty();
        }
        var claims = state.section("Claims");
        if (state.opening() > 0 && server.getTickCount() % 1200 == 0) {
            for (String key : java.util.List.copyOf(claims.getAllKeys())) {
                if (claims.getCompound(key).getLong("Expires") <= state.opening()) {
                    claims.remove(key);
                    ledger.setDirty();
                }
            }
        }
        var wars = state.section("Wars");
        var sieges = SiegeSavedData.get(server);
        for (String key : wars.getAllKeys()) {
            var war = wars.getCompound(key);
            Stage stage = IslandWarState.stage(war, state.opening());
            if (!IslandWarState.ongoing(stage)) continue;
            if (stage == Stage.ATTACK_SETTLEMENT) {
                settleVictory(server, ledger, war);
                continue;
            }
            if (stage == Stage.DEFENSE_SETTLEMENT) {
                settleDefense(server, ledger, war, sieges);
                continue;
            }
            if (stage == Stage.FIGHTING || stage == Stage.INTERMISSION) {
                advanceBattle(server, ledger, war, stage, now, open, sieges);
                continue;
            }
            long day = war.getLong("ReadyOpening");
            long today = now.toLocalDate().toEpochDay();
            boolean windowEnded = war.contains("ReadyDate")
                    && (today > war.getLong("ReadyDate")
                        || today == war.getLong("ReadyDate") && now.getHour() >= ServerSchedule.SIEGE_START_CUTOFF_HOUR);
            if (stage == Stage.READY && !war.contains("ReadyDate")) {
                if (!open) continue;
                if (!IslandWarState.canAnnounceStart(now)) {
                    war.putLong("ReadyOpening", state.opening() + 1L);
                    ledger.setDirty();
                    continue;
                }
                war.putLong("ReadyOpening", state.opening());
                day = state.opening();
                war.putLong("ReadyDate", today);
                ledger.setDirty();
            }
            if (stage == Stage.READY && (windowEnded || state.opening() > day)) {
                if (validTarget(server, war, sieges)) settle(ledger, war, war.getUUID("Defender"), Stage.FORFEITED);
                else settle(ledger, war, war.getUUID("Attacker"), Stage.REFUNDED);
            } else if (stage == Stage.PREPARING || stage == Stage.BATTLE_READY) {
                if (windowEnded || state.opening() != day || !validTarget(server, war, sieges)) {
                    settle(ledger, war, war.getUUID("Attacker"), Stage.REFUNDED);
                } else if (open && now.toInstant().toEpochMilli() >= war.getLong("StartAt")) {
                    IslandSiegeBattle.begin(ledger, war, server.overworld(), target(server, war), now, false);
                    announce(server, war, "battle_begin");
                }
            }
        }
    }

    private static void advanceBattle(MinecraftServer server, EconomyLedgerSavedData ledger, CompoundTag war,
                                      Stage stage, ZonedDateTime now, boolean open, SiegeSavedData sieges) {
        long time = now.toInstant().toEpochMilli();
        if (war.getLong("BattleSample") >= time / 1000L) return;
        var core = TerritorySavedData.get(server).coreById(war.getUUID("Core")).orElse(null);
        if (core == null || !core.nationId().equals(war.getUUID("Defender"))
                || core.state() != TerritorySavedData.CoreState.ACTIVE
                || !targetReason(server, sieges, war.getUUID("Attacker"), core).isEmpty()) {
            finishBattle(server, ledger, war, war.getUUID("Attacker"), Stage.REFUNDED, "battle_cancelled");
            return;
        }
        if (stage == Stage.INTERMISSION) {
            if (open && ledger.islandWars().opening() >= war.getLong("NextOpening")
                    && !now.toLocalTime().isBefore(java.time.LocalTime.of(20, 30))
                    && now.toLocalTime().isBefore(java.time.LocalTime.of(22, 0))) {
                var island = target(server, war);
                if (island.status() != TerritorySavedData.SiegeIslandStatus.READY
                        || !island.core().id().equals(war.getUUID("Core"))) {
                    finishBattle(server, ledger, war, war.getUUID("Attacker"), Stage.REFUNDED, "battle_cancelled");
                    return;
                }
                var nominalStart = now.toLocalDate().atTime(20, 30).atZone(now.getZone());
                IslandSiegeBattle.begin(ledger, war, server.overworld(), island, nominalStart, true);
                announce(server, war, "battle_begin");
            }
            return;
        }
        war.putLong("BattleSample", time / 1000L);
        switch (IslandSiegeBattle.update(ledger, war, server.overworld(), time)) {
            case ACTIVE -> { }
            case CONTINUE -> {
                war.putString("Stage", Stage.INTERMISSION.name());
                war.putLong("NextOpening", ledger.islandWars().opening() + 1L);
                war.putBoolean("AirControl", false);
                IslandSiegeBattle.clearHud(war.getUUID("Id"));
                ledger.setDirty();
                announce(server, war, "battle_intermission");
            }
            case ATTACKER -> {
                war.putString("Stage", Stage.ATTACK_SETTLEMENT.name());
                ledger.setDirty();
                server.overworld().getDataStorage().save();
                settleVictory(server, ledger, war);
            }
            case DEFENDER -> {
                war.putLong("TruceEnd", OpenTimeService.now(server) + S2TerritoryConfig.peaceTruceTicks());
                war.putString("Stage", Stage.DEFENSE_SETTLEMENT.name());
                ledger.setDirty();
                server.overworld().getDataStorage().save();
                settleDefense(server, ledger, war, sieges);
            }
        }
    }

    static String adminAction(MinecraftServer server, int islandId, boolean cancel) {
        var ledger = EconomyLedgerSavedData.get(server);
        var state = ledger.islandWars();
        var matches = state.adminWars().stream().filter(w -> w.getInt("Island") == islandId).toList();
        if (matches.size() != 1) return "admin_missing";
        var war = matches.getFirst();
        var stage = IslandWarState.stage(war, state.opening());
        if (!cancel && !IslandWarState.canSkip(stage)) return "not_ready";
        long guarantee = war.getLong("Guarantee");
        if (guarantee <= 0 || ledger.balance(Account.escrow(war.getUUID("Id"))) != guarantee) return "admin_escrow";
        if (cancel) {
            finishBattle(server, ledger, war, war.getUUID("Attacker"), Stage.REFUNDED, "admin_cancelled");
            return IslandWarState.stage(war, state.opening()) == Stage.REFUNDED ? "" : "admin_escrow";
        }
        if (!SkyIslandDensity.isSky(server.overworld())
                || !validTarget(server, war, SiegeSavedData.get(server))) return "target_changed";
        var now = ZonedDateTime.now(ServerSchedule.ZONE);
        IslandSiegeBattle.begin(ledger, war, server.overworld(), target(server, war), now, stage == Stage.INTERMISSION);
        // An operator may start a real battle after the usual 22:30 cutoff.
        war.putLong("BattleEnd", now.plusMinutes(90).toInstant().toEpochMilli());
        announce(server, war, "battle_begin");
        return "";
    }

    private static void settleDefense(MinecraftServer server, EconomyLedgerSavedData ledger, CompoundTag war,
                                      SiegeSavedData sieges) {
        long remaining = Math.max(0, war.getLong("TruceEnd") - OpenTimeService.now(server));
        sieges.startPeaceTruce(war.getUUID("Attacker"), war.getUUID("Defender"), remaining);
        server.overworld().getDataStorage().save();
        finishBattle(server, ledger, war, war.getUUID("Defender"), Stage.LOST, "battle_defended");
    }

    private static void settleVictory(MinecraftServer server, EconomyLedgerSavedData ledger, CompoundTag war) {
        UUID attacker = war.getUUID("Attacker");
        UUID defender = war.getUUID("Defender");
        int island = war.getInt("Island");
        if (!TerritorySavedData.get(server).transferSiegeIsland(island, war.getUUID("Core"), defender, attacker)) {
            finishBattle(server, ledger, war, attacker, Stage.REFUNDED, "battle_cancelled");
            return;
        }
        com.ruskserver.moveearth_addtional.plant.PlantService.transferIslandPlants(server, island, defender, attacker);
        server.overworld().getDataStorage().save();
        ledger.islandWars().section("Claims").remove(attacker + ":" + island);
        finishBattle(server, ledger, war, attacker, Stage.WON, "battle_captured");
    }

    private static void finishBattle(MinecraftServer server, EconomyLedgerSavedData ledger, CompoundTag war,
                                     UUID recipient, Stage result, String message) {
        settle(ledger, war, recipient, result);
        if (IslandWarState.stage(war, ledger.islandWars().opening()) != result) return;
        IslandSiegeBattle.clearHud(war.getUUID("Id"));
        IslandSiegeBattle.releaseFlags(server.overworld(), war);
        announce(server, war, message);
    }

    static void settle(EconomyLedgerSavedData ledger, CompoundTag war, UUID recipient, Stage result) {
        UUID id = war.getUUID("Id");
        UUID receipt = UUID.nameUUIDFromBytes(("island-war-settlement:" + id).getBytes(StandardCharsets.UTF_8));
        var transfer = ledger.transfer(receipt, Account.escrow(id), Account.nation(recipient),
                war.getLong("Guarantee"), "island_war_settlement", id);
        if (applied(transfer)) {
            war.putString("Stage", result.name());
            ledger.setDirty();
        }
    }

    private static boolean applied(EconomyLedgerSavedData.Result result) {
        return result == EconomyLedgerSavedData.Result.APPLIED || result == EconomyLedgerSavedData.Result.ALREADY_APPLIED;
    }

    public static CompoundTag act(ServerPlayer player, Action action, ResourceLocation dimension, ChunkPos chunk,
                                  UUID reference, long expectedPrice) {
        var server = player.server;
        if (!SkyIslandDensity.isSky(server.overworld())) return message("invalid_island");
        var now = ZonedDateTime.now(ServerSchedule.ZONE);
        advance(server, now);
        var nations = NationSavedData.get(server);
        var nation = nations.nationFor(player.getUUID()).orElse(null);
        if (nation == null) return message("no_nation");
        UUID attacker = nation.id();
        boolean manager = nations.can(player.getUUID(), S2Permission.MANAGE_SIEGE);
        var ledger = EconomyLedgerSavedData.get(server);
        var state = ledger.islandWars();
        var territories = TerritorySavedData.get(server);
        var wars = state.section("Wars");
        var sieges = SiegeSavedData.get(server);

        if (action == Action.LIST || action == Action.START) {
            var response = message("overview");
            var rows = new ListTag();
            for (String key : wars.getAllKeys()) {
                var entry = wars.getCompound(key);
                Stage stage = IslandWarState.stage(entry, state.opening());
                if (!IslandWarState.ongoing(stage)) continue;
                boolean outgoing = entry.getUUID("Attacker").equals(attacker);
                if (!outgoing && !entry.getUUID("Defender").equals(attacker)) continue;
                var row = new CompoundTag();
                row.putUUID("Id", entry.getUUID("Id"));
                row.putInt("Island", entry.getInt("Island"));
                row.putLong("Guarantee", entry.getLong("Guarantee"));
                if (stage == Stage.PREPARING || stage == Stage.BATTLE_READY) row.putLong("StartAt", entry.getLong("StartAt"));
                if (stage == Stage.FIGHTING) {
                    row.putLong("BattleEnd", entry.getLong("BattleEnd"));
                    row.putInt("BattleDay", entry.getInt("BattleDay"));
                    row.putInt("HeldFlags", entry.getInt("HeldFlags"));
                    row.putInt("RequiredFlags", IslandSiegeBattle.required(entry.getList("Points",
                            net.minecraft.nbt.Tag.TAG_COMPOUND).size()));
                }
                row.putString("Stage", stage.name());
                row.putBoolean("Outgoing", outgoing);
                row.putString("Opponent", nations.nation(entry.getUUID(outgoing ? "Defender" : "Attacker"))
                        .map(NationSavedData.Nation::name).orElse("—"));
                row.putLong("Wait", Math.max(0, entry.getLong(
                        stage == Stage.INTERMISSION ? "NextOpening" : "ReadyOpening") - state.opening()));
                row.putString("StartReason", outgoing && manager ? startReason(server, entry, stage, now, sieges) : "permission");
                rows.add(row);
            }
            if (action == Action.START) {
                var war = wars.getCompound(reference.toString());
                if (!manager || !war.hasUUID("Id") || !attacker.equals(war.getUUID("Attacker"))) return message("permission");
                String reason = startReason(server, war, IslandWarState.stage(war, state.opening()), now, sieges);
                if (!reason.isEmpty()) return message(reason);
                war.putLong("StartAt", now.plusMinutes(IslandWarState.PREPARATION_MINUTES).toInstant().toEpochMilli());
                war.putString("Stage", Stage.PREPARING.name());
                ledger.setDirty();
                announce(server, war, "preparation_notice");
                return act(player, Action.LIST, dimension, chunk, reference, 0);
            }
            response.put("Wars", rows);
            response.putInt("Influence", state.influence(attacker));
            return response;
        }

        var island = territories.inspectSiegeIsland(dimension, chunk);
        if (island.status() != TerritorySavedData.SiegeIslandStatus.READY) return message("invalid_island");
        var core = island.core();
        if (core.nationId().equals(attacker) || nations.isAllied(attacker, core.nationId())) return message("friendly");
        String reason = targetReason(server, sieges, attacker, core);
        if (!reason.isEmpty()) return message(reason);
        long guarantee = IslandWarState.guarantee(island.chunks().size());
        int influenceCost = influenceCost(territories, attacker, core);
        UUID quoteKey = UUID.nameUUIDFromBytes((island.id() + ":" + core.id() + ":" + core.nationId())
                .getBytes(StandardCharsets.UTF_8));
        var claims = state.section("Claims");
        String claimKey = attacker + ":" + island.id();
        var existing = claims.getCompound(claimKey);
        boolean hasClaim = existing.hasUUID("Core") && core.id().equals(existing.getUUID("Core"))
                && core.nationId().equals(existing.getUUID("Owner")) && existing.getLong("Expires") > state.opening();
        boolean busy = false;
        for (String key : wars.getAllKeys()) {
            var other = wars.getCompound(key);
            if (!IslandWarState.ongoing(IslandWarState.stage(other, state.opening()))) continue;
            if (other.getInt("Island") == island.id()
                    || involves(other, attacker) || involves(other, core.nationId())) {
                busy = true;
                break;
            }
        }
        // Only bypass the UI action window. Never advance global opening counters for an operator.
        boolean open = IslandWarState.canFileAt(now, player.hasPermissions(2));
        String claimReason = !manager ? "permission" : !open ? "closed"
                : hasClaim ? "claimed" : state.influence(attacker) < influenceCost ? "influence_short" : "";
        String noticeReason = !manager ? "permission" : !open ? "closed" : !hasClaim ? "claim_required"
                : busy ? "busy" : ledger.balance(Account.nation(attacker)) < guarantee ? "funds_short" : "";
        if (action == Action.CLAIM || action == Action.NOTICE) {
            if (!quoteKey.equals(reference) || expectedPrice != (action == Action.CLAIM ? influenceCost : guarantee)) {
                return message("quote_changed");
            }
        }
        if (action == Action.CLAIM) {
            if (!claimReason.isEmpty()) return message(claimReason);
            var claim = new CompoundTag();
            claim.putUUID("Core", core.id());
            claim.putUUID("Owner", core.nationId());
            claim.putLong("Expires", state.opening() + IslandWarState.CLAIM_OPENINGS);
            claims.put(claimKey, claim);
            state.setInfluence(attacker, state.influence(attacker) - influenceCost);
            ledger.setDirty();
            server.getPlayerList().broadcastSystemMessage(text("claim_notice", nation.name(), island.id()), false);
            return act(player, Action.QUOTE, dimension, chunk, reference, 0);
        }
        if (action == Action.NOTICE) {
            if (!noticeReason.isEmpty()) return message(noticeReason);
            UUID id = UUID.randomUUID();
            if (!applied(ledger.transfer(id, Account.nation(attacker), Account.escrow(id), guarantee, "island_war_guarantee", id)))
                return message("funds_short");
            var war = new CompoundTag();
            war.putUUID("Id", id);
            war.putUUID("Attacker", attacker);
            war.putUUID("Defender", core.nationId());
            war.putUUID("Core", core.id());
            war.putInt("Island", island.id());
            war.putInt("X", chunk.x);
            war.putInt("Z", chunk.z);
            war.putString("Dimension", dimension.toString());
            war.putLong("Guarantee", guarantee);
            war.putLong("ReadyOpening", state.opening() + IslandWarState.NEGOTIATION_OPENINGS);
            war.putString("Stage", Stage.NEGOTIATING.name());
            wars.put(id.toString(), war);
            ledger.setDirty();
            announce(server, war, "war_notice");
            return act(player, Action.LIST, dimension, chunk, reference, 0);
        }

        var quote = message("quote");
        quote.putUUID("QuoteKey", quoteKey);
        quote.putString("Opponent", nations.nation(core.nationId()).map(NationSavedData.Nation::name).orElse("—"));
        quote.putInt("Island", island.id());
        quote.putInt("Chunks", island.chunks().size());
        quote.putLong("Guarantee", guarantee);
        quote.putInt("Influence", state.influence(attacker));
        quote.putInt("ClaimCost", influenceCost);
        quote.putLong("ClaimLeft", hasClaim ? existing.getLong("Expires") - state.opening() : 0);
        quote.putString("ClaimReason", claimReason);
        quote.putString("NoticeReason", noticeReason);
        return quote;
    }

    private static int influenceCost(TerritorySavedData territories, UUID nation, TerritorySavedData.CoreRecord target) {
        double distance = territories.cores().stream().filter(core -> core.nationId().equals(nation)
                        && core.dimension().equals(target.dimension()) && core.state() == TerritorySavedData.CoreState.ACTIVE)
                .mapToDouble(core -> Math.hypot((double) core.pos().getX() - target.pos().getX(),
                        (double) core.pos().getZ() - target.pos().getZ())).min().orElse(0d);
        return IslandWarState.claimCost(distance);
    }

    private static String startReason(MinecraftServer server, CompoundTag war, Stage stage, ZonedDateTime now,
                                      SiegeSavedData sieges) {
        if (stage != Stage.READY) return "not_ready";
        if (!war.contains("ReadyDate") || war.getLong("ReadyDate") != now.toLocalDate().toEpochDay()
                || !IslandWarState.canAnnounceStart(now)) return "start_window";
        var escrow = Account.escrow(war.getUUID("Id"));
        if (EconomyLedgerSavedData.get(server).balance(escrow) != war.getLong("Guarantee")) return "funds_short";
        return validTarget(server, war, sieges) ? "" : "target_changed";
    }

    private static boolean validTarget(MinecraftServer server, CompoundTag war, SiegeSavedData sieges) {
        var island = target(server, war);
        return island.status() == TerritorySavedData.SiegeIslandStatus.READY && island.id() == war.getInt("Island")
                && island.core().id().equals(war.getUUID("Core")) && island.core().nationId().equals(war.getUUID("Defender"))
                && targetReason(server, sieges, war.getUUID("Attacker"), island.core()).isEmpty();
    }

    private static TerritorySavedData.SiegeIsland target(MinecraftServer server, CompoundTag war) {
        return TerritorySavedData.get(server).inspectSiegeIsland(ResourceLocation.parse(war.getString("Dimension")),
                new ChunkPos(war.getInt("X"), war.getInt("Z")));
    }

    private static String targetReason(MinecraftServer server, SiegeSavedData sieges, UUID attacker,
                                       TerritorySavedData.CoreRecord core) {
        var nations = NationSavedData.get(server);
        if (nations.nation(attacker).isEmpty() || nations.isAllied(attacker, core.nationId())) return "friendly";
        if (sieges.isPeaceTruceActive(attacker, core.nationId()) || sieges.isNationSettlementProtected(attacker)
                || sieges.isNationSettlementProtected(core.nationId()) || sieges.isCoreLocked(core.id())
                || sieges.isCoreSettlementProtected(core.id())) return "protected";
        if (TreatyAccess.combatReason(new SiegeService.AttackAttribution(attacker, null, "island_war"),
                server.overworld(), core.pos(), core.nationId(), Target.BLOCK) != null) return "protected";
        return "";
    }

    private static boolean involves(CompoundTag war, UUID nation) {
        return war.getUUID("Attacker").equals(nation) || war.getUUID("Defender").equals(nation);
    }

    private static void announce(MinecraftServer server, CompoundTag war, String key) {
        var nations = NationSavedData.get(server);
        for (var player : server.getPlayerList().getPlayers()) {
            if (nations.nationIdFor(player.getUUID()).filter(nation -> involves(war, nation)).isPresent()) {
                player.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.info(text(key, war.getInt("Island"))));
            }
        }
    }

    private static CompoundTag message(String key) {
        var data = new CompoundTag();
        data.putString("Result", key);
        return data;
    }

    public static Component text(String key, Object... args) {
        return Component.translatable("screen.moveearth_addtional.island_war." + key, args);
    }
}
