package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.CompatEventHandler;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.DefenseFlagBlock;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.flight.FlightControl;
import com.ruskserver.moveearth_addtional.flight.Moorings;
import com.ruskserver.moveearth_addtional.handler.CapitalSpawnHandler;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.time.ZonedDateTime;
import net.neoforged.neoforge.network.PacketDistributor;
import com.ruskserver.moveearth_addtional.s2.siege.BattleHud.Goal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;

import static com.ruskserver.moveearth_addtional.s2.siege.IslandWarService.text;
import static com.ruskserver.moveearth_addtional.s2.siege.IslandWarState.Stage;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class IslandSiegeBattle {
    public static final int FLAG_RADIUS = 6;
    public static final int FLAG_HEIGHT_TOLERANCE = 4;
    static final int MAX_FLAGS = 4;
    static final int FLAG_SECONDS = 45;
    static final int CORE_SECONDS = 300;
    static final int COLLAPSE_SECONDS = 900;
    private static final int PILOT_ABSENCE_SECONDS = 600;
    private static final int EQUIPMENT_RANGE = 32;
    private static final int EMERGENCY_SECONDS = 90;
    private static final int EMERGENCY_COOLDOWN_SECONDS = 300;
    private static final Map<UUID, ServerBossEvent> HUD = new HashMap<>();

    private record Audience(List<ServerPlayer> viewers) {}
    private static final Map<UUID, Audience> AUDIENCES = new HashMap<>();

    public record ContactScope(Set<UUID> opponents, Set<UUID> carriers) {
        private ContactScope merge(ContactScope other) {
            var enemies = new HashSet<>(opponents);
            enemies.addAll(other.opponents);
            var ships = new HashSet<>(carriers);
            ships.addAll(other.carriers);
            return new ContactScope(Set.copyOf(enemies), Set.copyOf(ships));
        }
    }

    /** The HUD audience may be empty during login or between HUD updates. Read the actual wars. */
    public static Map<UUID, ContactScope> contactScopes(ServerLevel level) {
        if (level != level.getServer().overworld()) return Map.of();
        var state = EconomyLedgerSavedData.get(level.getServer()).islandWars();
        return contactScopes(state, System.currentTimeMillis(), ship -> VehicleSavedData.get(level.getServer())
                .onBody(level.dimension().location(), ship).orElse(null));
    }

    static Map<UUID, ContactScope> contactScopes(IslandWarState state, long now,
            java.util.function.Function<UUID, VehicleSavedData.VehicleRecord> coreFor) {
        var sides = new HashMap<UUID, ContactScope>();
        var wars = state.section("Wars");
        for (String id : wars.getAllKeys()) {
            var war = wars.getCompound(id);
            if (!Stage.FIGHTING.name().equals(war.getString("Stage")) || now >= war.getLong("BattleEnd")
                    || !war.hasUUID("Attacker") || !war.hasUUID("Defender")) continue;
            var attacker = war.getUUID("Attacker");
            var defender = war.getUUID("Defender");
            var ids = new HashSet<UUID>();
            for (String key : war.getCompound("HudCarriers").getAllKeys()) {
                UUID ship;
                try { ship = UUID.fromString(key); }
                catch (IllegalArgumentException invalid) { continue; }
                var core = coreFor.apply(ship);
                if (core != null && core.health() > 0 && (attacker.equals(core.nationId()) || defender.equals(core.nationId()))
                        && IslandWarState.isCarrier(war, core.nationId(), ship, core.id())) ids.add(ship);
            }
            var carriers = Set.copyOf(ids);
            sides.merge(attacker, new ContactScope(Set.of(defender), carriers), ContactScope::merge);
            sides.merge(defender, new ContactScope(Set.of(attacker), carriers), ContactScope::merge);
        }
        return sides;
    }

    private IslandSiegeBattle() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void validateFlagPlacement(BlockEvent.EntityPlaceEvent event) {
        if (!event.getPlacedBlock().is(ModBlocks.DEFENSE_FLAG.get())
                || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || !canPlace(level, player, event.getPos())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                player.displayClientMessage(text("flag_placement"), true);
            }
            return;
        }
        var target = TerritorySavedData.get(level.getServer()).inspectSiegeIsland(
                level.dimension().location(), new ChunkPos(event.getPos())).core();
        var ledger = EconomyLedgerSavedData.get(level.getServer());
        if (ledger.islandWars().putFlag(target.id(), event.getPos().asLong())) ledger.setDirty();
    }

    private static boolean canPlace(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (RealPlayers.real(player) == null || LunarShips.isBackingChunk(level, pos.getX() >> 4, pos.getZ() >> 4)) return false;
        var territories = TerritorySavedData.get(player.server);
        var target = territories.inspectSiegeIsland(level.dimension().location(), new ChunkPos(pos));
        if (target.status() != TerritorySavedData.SiegeIslandStatus.READY) return false;
        var nation = NationSavedData.get(player.server);
        var core = target.core();
        var state = EconomyLedgerSavedData.get(player.server).islandWars();
        if (!nation.nationIdFor(player.getUUID()).filter(core.nationId()::equals).isPresent()
                || !nation.can(player.getUUID(), S2Permission.MANAGE_TERRITORY)
                || state.reservesCore(core.id())) return false;
        var positions = state.flags(core.id());
        return positions.size() < MAX_FLAGS && !positions.contains(pos.asLong());
    }

    public static void removeFlag(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return;
        var ledger = EconomyLedgerSavedData.get(level.getServer());
        if (ledger.islandWars().removeFlag(pos.asLong())) ledger.setDirty();
    }

    @SubscribeEvent
    public static void protectFlag(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getState().is(ModBlocks.DEFENSE_FLAG.get())) return;
        if (protectsBlock(level, event.getPos(), false)) event.setCanceled(true);
    }

    public static boolean protectsBlock(ServerLevel level, BlockPos pos, boolean coreBlock) {
        var territories = TerritorySavedData.get(level.getServer());
        var core = (coreBlock ? territories.core(level.dimension().location(), pos)
                : territories.controllingCore(level.getServer(), level.dimension().location(), pos)).orElse(null);
        return IslandWarService.controlsLegacyStart(level, core);
    }

    @SubscribeEvent
    public static void returningPlayer(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var ledger = EconomyLedgerSavedData.get(player.server);
        var state = ledger.islandWars();
        UUID nation = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        if (nation == null) return;
        for (String key : state.section("Wars").getAllKeys()) {
            var war = state.section("Wars").getCompound(key);
            if (IslandWarState.stage(war, state.opening()) == Stage.FIGHTING
                    && nation.equals(war.getUUID("Attacker")) && !returned(war, player.getUUID())) {
                returnPlayer(player, war, ledger);
            }
        }
    }

    static void begin(EconomyLedgerSavedData ledger, CompoundTag war, ServerLevel level,
                      TerritorySavedData.SiegeIsland island, ZonedDateTime now, boolean continued) {
        if (!continued) {
            var points = new ListTag();
            for (long address : ledger.islandWars().flags(island.core().id())) {
                var pos = BlockPos.of(address);
                if (!island.chunks().contains(new ChunkPos(pos).toLong())) continue;
                if (level.hasChunkAt(pos) && !level.getBlockState(pos).is(ModBlocks.DEFENSE_FLAG.get())) continue;
                var point = new CompoundTag();
                point.putLong("Pos", address);
                points.add(point);
            }
            war.put("Points", points);
            war.putLong("EquipmentCutoff", level.getGameTime());
            war.putInt("Fortification", island.core().maximumHealth());
            war.putInt("MaxFortification", island.core().maximumHealth());
        }
        war.putLong("BattleEnd", Math.min(now.plusMinutes(90).toInstant().toEpochMilli(),
                now.toLocalDate().atTime(22, 30).atZone(now.getZone()).toInstant().toEpochMilli()));
        war.putInt("BattleDay", continued ? 2 : 1);
        war.putLong("BattleOpening", ledger.islandWars().opening());
        war.putInt("Occupation", 0);
        war.putInt("Collapse", 0);
        war.putBoolean("AirControl", false);
        war.put("Returned", new CompoundTag());
        war.put("Pilots", new CompoundTag());
        war.putString("Stage", Stage.FIGHTING.name());
        ledger.setDirty();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (NationSavedData.get(level.getServer()).nationIdFor(player.getUUID())
                    .filter(war.getUUID("Attacker")::equals).isPresent()) returnPlayer(player, war, ledger);
        }
    }

    private static boolean returned(CompoundTag war, UUID player) {
        return war.getCompound("Returned").getBoolean(player.toString());
    }

    private static void returnPlayer(ServerPlayer player, CompoundTag war, EconomyLedgerSavedData ledger) {
        player.stopRiding();
        if (CapitalSpawnHandler.spawnAtCapital(player, war.getUUID("Attacker"))) {
            war.getCompound("Returned").putBoolean(player.getUUID().toString(), true);
            ledger.setDirty();
        }
    }

    enum Outcome { ACTIVE, CONTINUE, ATTACKER, DEFENDER }

    static Outcome update(EconomyLedgerSavedData ledger, CompoundTag war, ServerLevel level, long time) {
        var points = war.getList("Points", Tag.TAG_COMPOUND);
        int needed = required(points.size());
        int controlled = held(points);
        if (time >= war.getLong("BattleEnd")) {
            return war.getInt("BattleDay") == 1 && (needed > 0 && controlled >= needed
                    || war.getInt("Fortification") < war.getInt("MaxFortification")) ? Outcome.CONTINUE : Outcome.DEFENDER;
        }
        UUID attacker = war.getUUID("Attacker"), defender = war.getUUID("Defender");
        var nations = NationSavedData.get(level.getServer());
        var core = TerritorySavedData.get(level.getServer()).coreById(war.getUUID("Core")).orElse(null);
        if (core == null) return Outcome.DEFENDER;
        var land = SkyIslandClaimAtlas.footprint(war.getInt("Island"));
        long elapsed = war.getLong("ActiveSeconds") + 1;
        war.putLong("ActiveSeconds", elapsed);
        var attacking = new ArrayList<ServerPlayer>();
        var defending = new ArrayList<ServerPlayer>();
        var viewers = new ArrayList<ServerPlayer>();
        var flags = new ArrayList<IslandWarPackets.Flag>(points.size());
        for (var player : level.players()) {
            UUID nation = nations.nationIdFor(player.getUUID()).orElse(null);
            if (!attacker.equals(nation) && !defender.equals(nation)) continue;
            if (player.isSpectator() || RealPlayers.real(player) == null) continue;
            viewers.add(player);
            if (player.isCreative()) continue;
            if (attacker.equals(nation) && !returned(war, player.getUUID())) {
                returnPlayer(player, war, ledger);
                continue;
            }
            if (!player.isAlive() || player.isPassenger() || CompatEventHandler.isPlayerDown(player)
                    || !land.contains(new ChunkPos(BlockPos.containing(VehicleSpace.worldPosition(player))).toLong())
                    || VehicleSpace.isStandingOnVehicle(level, player)) continue;
            if (attacker.equals(nation)) attacking.add(player);
            else defending.add(player);
        }
        int[] air = airPresence(level, war, land, time);
        boolean airControl = air[0] > 0 && air[1] == 0;
        war.putBoolean("AirControl", airControl);
        for (int i = 0; i < points.size(); i++) {
            var point = points.getCompound(i);
            var pos = BlockPos.of(point.getLong("Pos"));
            boolean attackPresent = near(attacking, pos), defensePresent = near(defending, pos);
            advancePoint(point, attackPresent, defensePresent, elapsed);
            flags.add(new IslandWarPackets.Flag(pos, point.getBoolean("Attacker"), attackPresent && defensePresent));
            if (level.hasChunkAt(pos)) {
                var block = level.getBlockState(pos);
                int appearance = attackPresent && defensePresent ? 1 : point.getBoolean("Attacker") ? 2 : 0;
                if (block.is(ModBlocks.DEFENSE_FLAG.get()) && block.getValue(DefenseFlagBlock.CONTROL) != appearance) {
                    level.setBlock(pos, block.setValue(DefenseFlagBlock.CONTROL, appearance), 2);
                }
            }
        }
        controlled = held(points);
        war.putInt("HeldFlags", controlled);
        boolean gatesOpen = coreAccessible(airControl, controlled, points.size());
        boolean atCore = near(attacking, core.pos());
        boolean contested = near(defending, core.pos());
        if (gatesOpen && war.getInt("Fortification") == 0 && atCore && !contested) {
            war.putInt("Occupation", war.getInt("Occupation") + 1);
        }
        int seconds = air[0] == 0 && controlled == 0 && attacking.isEmpty() ? war.getInt("Collapse") + 1 : 0;
        war.putInt("Collapse", seconds);
        ledger.setDirty();
        showHud(war, controlled, needed, air, atCore, contested, viewers, flags, time);
        if (war.getInt("Occupation") >= CORE_SECONDS) return Outcome.ATTACKER;
        if (seconds >= COLLAPSE_SECONDS) return Outcome.DEFENDER;
        return Outcome.ACTIVE;
    }

    private static int[] airPresence(ServerLevel level, CompoundTag war, java.util.Set<Long> land, long time) {
        var ledger = war.getCompound("Pilots");
        if (!war.contains("Pilots")) war.put("Pilots", ledger);
        var centers = LunarShips.hullCenters(level);
        UUID attacker = war.getUUID("Attacker"), defender = war.getUUID("Defender");
        int attackShips = 0, defenseShips = 0;
        for (var hull : VehicleSavedData.get(level.getServer()).all()) {
            UUID id = hull.subLevelId();
            if (id == null || hull.health() <= 0 || !hull.dimension().equals(level.dimension().location())
                    || !attacker.equals(hull.nationId()) && !defender.equals(hull.nationId())) continue;
            String key = id.toString();
            var pilot = FlightControl.pilot(level, id);
            if (pilot != null && pilot.isAlive() && !pilot.isSpectator() && !CompatEventHandler.isPlayerDown(pilot)) {
                ledger.putLong(key, time);
            } else if (!ledger.contains(key)) ledger.putLong(key, time);
            var center = centers.get(id);
            if (center == null || Moorings.locked(level, id) || time - ledger.getLong(key) >= PILOT_ABSENCE_SECONDS * 1000L) continue;
            var chunk = new ChunkPos(BlockPos.containing(center));
            if (!land.contains(chunk.toLong()) || center.y < SkyIslandClaimAtlas.surfaceTopAt(chunk.x, chunk.z) + 8) continue;
            if (attacker.equals(hull.nationId())) attackShips++;
            else defenseShips++;
        }
        return new int[]{attackShips, defenseShips};
    }

    static int required(int points) { return (points + 1) / 2; }

    static boolean coreAccessible(boolean airControl, int held, int flags) {
        return airControl && held >= required(flags);
    }

    private static int held(ListTag points) {
        int n = 0;
        for (int i = 0; i < points.size(); i++) if (points.getCompound(i).getBoolean("Attacker")) n++;
        return n;
    }

    static void advancePoint(CompoundTag point, boolean attackers, boolean defenders, long time) {
        if (attackers == defenders) return;
        boolean captured = point.getBoolean("Attacker");
        if (attackers == captured) {
            point.putInt("Progress", 0);
            return;
        }
        int progress = point.getInt("Progress") + 1;
        if (progress >= FLAG_SECONDS) {
            point.putBoolean("Attacker", attackers);
            point.remove("EmergencyUntil");
            if (!attackers && time >= point.getLong("EmergencyCooldown")) {
                point.putLong("EmergencyUntil", time + EMERGENCY_SECONDS);
                point.putLong("EmergencyCooldown", time + EMERGENCY_COOLDOWN_SECONDS);
            }
            progress = 0;
        }
        point.putInt("Progress", progress);
    }

    private static boolean near(List<ServerPlayer> group, BlockPos point) {
        for (var p : group) {
            Vec3 pos = VehicleSpace.worldPosition(p);
            double x = pos.x - point.getX() - .5, z = pos.z - point.getZ() - .5;
            if (p.onGround() && x*x + z*z <= FLAG_RADIUS * FLAG_RADIUS
                    && Math.abs(pos.y - point.getY()) <= FLAG_HEIGHT_TOLERANCE) return true;
        }
        return false;
    }

    public enum DefenseSupply { NORMAL, STOPPED, EMERGENCY }

    public static DefenseSupply defenseSupply(ServerLevel level, BlockPos pos, UUID nation, long installed) {
        if (nation == null || !level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                || LunarShips.isBackingChunk(level, pos.getX() >> 4, pos.getZ() >> 4)) return DefenseSupply.NORMAL;
        var territories = TerritorySavedData.get(level.getServer());
        var core = territories.controllingCore(level.getServer(), level.dimension().location(), pos).orElse(null);
        if (core == null || !nation.equals(core.nationId())) return DefenseSupply.NORMAL;
        var state = EconomyLedgerSavedData.get(level.getServer()).islandWars();
        var war = state.forCore(core.id());
        if (war == null || !isFighting(state, war) || !nation.equals(war.getUUID("Defender"))) {
            return DefenseSupply.NORMAL;
        }
        var points = war.getList("Points", Tag.TAG_COMPOUND);
        CompoundTag closest = null;
        double distance = EQUIPMENT_RANGE * EQUIPMENT_RANGE + 1;
        for (int i = 0; i < points.size(); i++) {
            var point = points.getCompound(i);
            var flag = BlockPos.of(point.getLong("Pos"));
            double next = pos.distSqr(flag);
            if (next < distance) {
                closest = point;
                distance = next;
            }
        }
        if (closest == null) return DefenseSupply.NORMAL;
        if (closest.getBoolean("Attacker")) return DefenseSupply.STOPPED;
        return installed < war.getLong("EquipmentCutoff") && closest.getLong("EmergencyUntil") > war.getLong("ActiveSeconds")
                ? DefenseSupply.EMERGENCY : DefenseSupply.NORMAL;
    }

    public static boolean hitFortification(ServerLevel level, BlockPos pos, UUID attacker, int damage) {
        if (damage <= 0) return false;
        var core = TerritorySavedData.get(level.getServer()).core(level.dimension().location(), pos).orElse(null);
        if (core == null) return false;
        var ledger = EconomyLedgerSavedData.get(level.getServer());
        var war = ledger.islandWars().forCore(core.id());
        if (war == null) return false;
        var points = war.getList("Points", Tag.TAG_COMPOUND);
        if (mayAttack(level, core, attacker) && coreAccessible(war.getBoolean("AirControl"), held(points), points.size())) {
            war.putInt("Fortification", Math.max(0, war.getInt("Fortification") - Math.min(damage, 100)));
            ledger.setDirty();
        }
        return true;
    }

    public static boolean mayAttack(ServerLevel level, TerritorySavedData.CoreRecord core, UUID attacker) {
        if (core == null || attacker == null) return false;
        var state = EconomyLedgerSavedData.get(level.getServer()).islandWars();
        var war = state.forCore(core.id());
        return war != null && isFighting(state, war) && attacker.equals(war.getUUID("Attacker"))
                && !SiegeSavedData.get(level.getServer()).isPeaceTruceActive(attacker, core.nationId())
                && !NationSavedData.get(level.getServer()).isAllied(attacker, core.nationId());
    }

    private static boolean isFighting(IslandWarState state, CompoundTag war) {
        return IslandWarState.stage(war, state.opening()) == Stage.FIGHTING
                && System.currentTimeMillis() < war.getLong("BattleEnd");
    }

    public static boolean opposingSides(ServerLevel level, BlockPos pos, UUID first, UUID second) {
        if (first == null || second == null) return false;
        var territories = TerritorySavedData.get(level.getServer());
        var core = territories.controllingCore(level.getServer(), level.dimension().location(), pos).orElse(null);
        if (core == null || !first.equals(core.nationId()) && !second.equals(core.nationId())) return false;
        return mayAttack(level, core, first.equals(core.nationId()) ? second : first);
    }

    private static void showHud(CompoundTag war, int count, int needed, int[] air, boolean atCore, boolean contested,
                                List<ServerPlayer> viewers, List<IslandWarPackets.Flag> flags, long time) {
        UUID id = war.getUUID("Id"), attacker = war.getUUID("Attacker");
        var previous = AUDIENCES.put(id, new Audience(viewers));
        if (previous != null) {
            for (var player : previous.viewers) if (!viewers.contains(player)) clearPlayer(player, id);
        }
        var bar = HUD.computeIfAbsent(id, unused -> new ServerBossEvent(Component.empty(),
                BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS));
        for (var player : List.copyOf(bar.getPlayers())) if (!viewers.contains(player)) bar.removePlayer(player);
        if (viewers.isEmpty()) return;

        int armor = war.getInt("Fortification"), occupation = war.getInt("Occupation");
        int collapse = war.getInt("Collapse") > 0 ? COLLAPSE_SECONDS - war.getInt("Collapse") : 0;
        int seconds = (int) Math.max(0, (war.getLong("BattleEnd") - time + 999) / 1000);
        Goal goal;
        float progress;
        int value = 0;
        if (count < needed) {
            goal = Goal.FLAGS;
            value = needed - count;
            progress = (float) count / needed;
        } else if (air[0] == 0 || air[1] > 0) {
            goal = air[0] == 0 ? Goal.FLY : Goal.AIR;
            progress = 0;
        } else if (armor > 0) {
            goal = Goal.ARMOR;
            value = armor;
            progress = 1 - (float) armor / Math.max(1, war.getInt("MaxFortification"));
        } else {
            goal = contested ? Goal.CONTESTED : atCore ? Goal.OCCUPY : Goal.CORE;
            value = CORE_SECONDS - occupation;
            progress = (float) occupation / CORE_SECONDS;
        }
        progress = Math.clamp(progress, 0f, 1f);
        var points = war.getList("Points", Tag.TAG_COMPOUND);
        var status = new ArrayList<BattleHud.Point>(flags.size());
        for (int i = 0; i < flags.size(); i++) {
            var flag = flags.get(i);
            status.add(new BattleHud.Point(flag.attacker(), flag.contested(), points.getCompound(i).getInt("Progress")));
        }
        Component legacy = switch (goal) {
            case FLAGS -> text("battle_flags", count, needed);
            case FLY -> text("battle_fly");
            case AIR -> text("battle_air");
            case ARMOR -> text("battle_fortification", armor);
            default -> text(contested ? "battle_contested" : atCore ? "battle_occupying" : "battle_infantry", value);
        };
        if (collapse > 0) legacy = legacy.copy().append("  •  ").append(text("battle_collapse", collapse));
        bar.setName(legacy);
        bar.setProgress(progress);
        var nations = NationSavedData.get(viewers.getFirst().server);
        for (var player : viewers) {
            boolean attacking = nations.nationIdFor(player.getUUID()).filter(attacker::equals).isPresent();
            if (!flags.isEmpty()) IslandWarPackets.Flags.send(player, id, attacking, flags);
            if (player.connection.hasChannel(BattleHud.TYPE)) {
                PacketDistributor.sendToPlayer(player, new BattleHud(id, player.level().dimension().location(),
                        attacking, goal, value, progress, seconds, collapse, status));
            } else bar.addPlayer(player);
        }
    }

    private static void clearPlayer(ServerPlayer player, UUID id) {
        if (player.hasDisconnected()) return;
        IslandWarPackets.Flags.send(player, id, false, List.of());
        if (player.connection.hasChannel(BattleHud.TYPE)) {
            PacketDistributor.sendToPlayer(player, new BattleHud(id, player.level().dimension().location(),
                    false, Goal.CLEAR, 0, 0, 0, 0, List.of()));
        }
    }

    static void releaseFlags(ServerLevel level, CompoundTag war) {
        var points = war.getList("Points", Tag.TAG_COMPOUND);
        for (int i = 0; i < points.size(); i++) {
            var pos = BlockPos.of(points.getCompound(i).getLong("Pos"));
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.DEFENSE_FLAG.get()) && state.getValue(DefenseFlagBlock.CONTROL) != 0) {
                level.setBlock(pos, state.setValue(DefenseFlagBlock.CONTROL, 0), 2);
            }
        }
    }

    static void clearHud(UUID war) {
        var bar = HUD.remove(war);
        if (bar != null) bar.removeAllPlayers();
        var audience = AUDIENCES.remove(war);
        if (audience != null) audience.viewers.forEach(player -> clearPlayer(player, war));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        HUD.values().forEach(ServerBossEvent::removeAllPlayers);
        HUD.clear();
        AUDIENCES.clear();
    }
}
