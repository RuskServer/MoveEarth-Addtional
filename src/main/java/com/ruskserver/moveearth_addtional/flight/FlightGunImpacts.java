package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import com.ruskserver.moveearth_addtional.s2.provenance.WorldMutationGuard;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class FlightGunImpacts {
    private static final Map<ServerLevel, List<Impact>> PENDING = new IdentityHashMap<>();
    private static final Map<ServerLevel, LinkedHashMap<Target, Damage>> DAMAGE = new IdentityHashMap<>();

    private record Target(BlockPos cell, UUID hull) {}
    private record Impact(UUID pilot, Target target, BlockPos worldCell, BlockState original, BlockWear wear, Direction face, boolean automatedTerrain) {}
    private record Damage(BlockState original, int points, long tick) {}

    private FlightGunImpacts() {}

    static void queueBurst(ServerLevel level, ServerPlayer pilot, BlockPos cell, UUID hull, Vec3 worldPoint) {
        queue(level, pilot, cell, hull, worldPoint, BlockWear.MALFUNCTION, null, false);
    }

    static void queue(ServerLevel level, ServerPlayer pilot, BlockPos cell, UUID hull, Vec3 worldPoint,
                      BlockWear wear, Direction face, boolean automatedTerrain) {
        if (RealPlayers.real(pilot) == null || pilot.isSpectator() || !level.hasChunkAt(cell)) return;
        var state = level.getBlockState(cell);
        if (state.isAir()) return;
        PENDING.computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new Impact(pilot.getUUID(), new Target(cell.immutable(), hull), BlockPos.containing(worldPoint), state, wear, face, automatedTerrain));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finish(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var impacts = PENDING.remove(level);
        var damage = DAMAGE.get(level);
        if (impacts == null && damage == null) return;
        if (damage == null) damage = DAMAGE.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        long now = level.getGameTime();
        // Refreshed cells move to the tail. Only visit expired entries on idle ticks.
        while (!damage.isEmpty() && BlockWear.expired(damage.firstEntry().getValue().tick(), now))
            damage.pollFirstEntry();
        if (impacts != null) {
            // Resolve the volley after Lunar has committed this tick's physics input and pose.
            for (var impact : impacts) apply(level, impact, damage, now);
        }
        if (damage.isEmpty()) DAMAGE.remove(level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PENDING.remove(level);
            DAMAGE.remove(level);
        }
    }

    private static void apply(ServerLevel level, Impact impact, LinkedHashMap<Target, Damage> damage, long now) {
        var pilot = level.getServer().getPlayerList().getPlayer(impact.pilot());
        if (RealPlayers.real(pilot) == null || pilot.serverLevel() != level || pilot.isSpectator()) return;
        var pos = impact.target().cell();
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(impact.worldCell())
                || level.getServer().isUnderSpawnProtection(level, impact.worldCell(), pilot)
                || !Objects.equals(impact.target().hull(), LunarShips.shipAtBacking(level, pos).orElse(null))) return;
        var state = level.getBlockState(pos);
        if (state != impact.original() || state.is(ModBlocks.TERRITORY_CORE.get())
                || state.is(ModBlocks.VEHICLE_CORE.get()) || state.is(ModBlocks.PRISON_INTAKE.get())) return;
        int durability = BlockWear.durability(state.getDestroySpeed(level, pos));
        if (durability == 0) return;

        var source = WorldMutationGuard.fromEntity(pilot);
        if (!source.attributable()) return;
        var nations = NationSavedData.get(level.getServer());
        var nation = nations.nationIdFor(pilot.getUUID()).orElse(null);
        if (impact.automatedTerrain()) {
            var owner = TerritorySavedData.get(level.getServer()).controllingNation(
                    level.getServer(), level.dimension().location(), pos).orElse(null);
            if (owner != null && !TurretCombat.hostile(nation, owner, nations.relation(nation, owner))) return;
            if (state.getBlock() instanceof TurretDisplayBlock) return;
        }
        var attack = new SiegeService.AttackAttribution(nation, pilot.getUUID(), "chain_gun");
        if (SiegeService.blocksTerrainAttack(attack, level, pos)
                || impact.target().hull() != null && SiegeService.blocksTerrainAttack(attack, level, impact.worldCell())) return;

        if (state.is(com.ruskserver.moveearth_addtional.block.ModBlocks.TERRITORY_CORE.get())
                && com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle.hitFortification(
                level, pos, nation, impact.wear().direct())) return;

        var earlier = damage.get(impact.target());
        int prior = earlier != null && earlier.original() == state ? earlier.points() : 0;
        if (impact.wear().direct() < durability - prior) {
            damage.putLast(impact.target(), new Damage(state, prior + impact.wear().direct(), now));
            return;
        }

        damage.remove(impact.target());
        try (var ignored = ActionContext.push(source)) {
            var replacement = state.getFluidState().createLegacyBlock();
            if (!WorldMutationGuard.allowsMutation(level, pos, replacement)) return;
            var broken = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, pilot));
            if (broken.isCanceled() || level.getBlockState(pos) != state) return;
            if (!level.destroyBlock(pos, false, pilot)) return;
        }
        // No splash from blocked, cancelled or partially damaged cells. Each neighbour
        // independently passes the same claim, actor, block and event checks.
        int splash = impact.wear().adjacent();
        if (splash == 0 || impact.face() == null) return;
        UUID hull = impact.target().hull();
        var secondary = new BlockWear(splash, 0);
        for (var direction : Direction.values()) {
            if (!BlockWear.adjacentFace(impact.face(), direction)) continue;
            var cell = pos.relative(direction);
            if (!level.hasChunkAt(cell)) continue;
            var neighbor = level.getBlockState(cell);
            if (neighbor.isAir() || neighbor.hasBlockEntity()) continue;
            var projected = hull == null ? Vec3.atCenterOf(cell)
                    : LunarShips.projectBacking(level, Vec3.atCenterOf(cell)).orElse(null);
            if (projected == null) continue;
            apply(level, new Impact(impact.pilot(), new Target(cell, hull), BlockPos.containing(projected),
                    neighbor, secondary, null, impact.automatedTerrain()), damage, now);
        }
    }
}
