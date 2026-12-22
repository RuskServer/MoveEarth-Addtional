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

import com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle;
import com.ruskserver.moveearth_addtional.flight.BlockWear.Result;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets.HitEffect;
import com.ruskserver.moveearth_addtional.block.ArmorShapes;
import com.ruskserver.moveearth_addtional.industry.SteamMachineBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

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
    private record Impact(UUID pilot, Target target, BlockPos worldCell, BlockState original, BlockWear wear, Direction face,
                          boolean automatedTerrain, AmmunitionDesign.Kind kind, Vec3 ray, CannonEffectPackets.CannonImpact fx) {}
    private static final class Outcome {
        int broken;
        double extent;
        boolean machinery;
    }
    private record Damage(BlockState original, int points, long tick) {}

    private FlightGunImpacts() {}

    static void queueBurst(ServerLevel level, ServerPlayer pilot, BlockPos cell, UUID hull, Vec3 worldPoint) {
        queue(level, pilot, cell, hull, worldPoint, BlockWear.MALFUNCTION, null, false,null,null,null);
    }

    static void queue(ServerLevel level, ServerPlayer pilot, BlockPos cell, UUID hull, Vec3 worldPoint,
                      BlockWear wear, Direction face, boolean automatedTerrain,
                      AmmunitionDesign.Kind kind, Vec3 ray, CannonEffectPackets.CannonImpact fx) {
        if (RealPlayers.real(pilot) == null || pilot.isSpectator() || !level.hasChunkAt(cell)) return;
        if (AirTdm.arena(level) && wear != BlockWear.MALFUNCTION && !AirTdm.mayHitHull(pilot, hull)) return;
        var state = level.getBlockState(cell);
        if (state.isAir()) return;
        PENDING.computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new Impact(pilot.getUUID(), new Target(cell.immutable(), hull), BlockPos.containing(worldPoint), state, wear, face, automatedTerrain,kind,ray,fx));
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
            var effects = new ArrayList<CannonEffectPackets.CannonImpact>();
            for (var impact : impacts) apply(level, impact, damage, now, effects);
            CannonEffectBroadcast.resolved(level,effects);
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

    private static void apply(ServerLevel level, Impact impact, LinkedHashMap<Target, Damage> damage, long now, List<CannonEffectPackets.CannonImpact> effects) {
        var pilot = level.getServer().getPlayerList().getPlayer(impact.pilot());
        if (RealPlayers.real(pilot) == null || pilot.serverLevel() != level || pilot.isSpectator()) return;
        var center = impact.target().cell();
        var result = new Outcome();
        BlockWear.Strike hit = (cell,points) -> strike(level,pilot,impact,damage,now,cell,points,result);
        var primary = hit.hit(center,impact.wear().direct());
        boolean burst = impact.kind()==AmmunitionDesign.Kind.BURST;
        if (primary==Result.BROKEN) {
            if (impact.wear().piercing() && impact.face()!=null && impact.ray()!=null && impact.fx()!=null) {
                var face = impact.fx().face();
                impact.wear().penetrate(center,face.point().subtract(Vec3.atLowerCornerOf(face.cell())),impact.ray(),hit);
            } else impact.wear().spread(center,impact.face(),hit);
        } else if (primary==Result.DAMAGED && burst && impact.wear().radius()>=1) {
            impact.wear().spread(center,impact.face(),true,hit);
        }
        if (impact.fx()==null || primary==Result.AIR) return;
        var type = primary==Result.BROKEN ? (burst ? HitEffect.BLAST :
                impact.wear().piercing() ? HitEffect.PIERCE : HitEffect.BREACH)
                : primary==Result.DAMAGED && burst ? HitEffect.SURFACE : HitEffect.DEFLECT;
        effects.add(impact.fx().resolved(type,result.broken,result.extent,result.machinery));
    }

    private static boolean machinery(BlockState state) {
        var block = state.getBlock();
        return block instanceof SteamMachineBlock || block instanceof ThrusterBlock
                || block instanceof FlightCockpitBlock || block instanceof ChainGunBlock;
    }

    private static int durability(BlockState state, ServerLevel level, BlockPos pos) {
        int base=BlockWear.durability(state.getDestroySpeed(level,pos));
        if (base==0 || !state.hasProperty(ArmorShapes.PAINT)) return base;
        if (state.getBlock() instanceof ArmorShapes.Vertical) return (base+1)/2;
        if (state.getBlock() instanceof ArmorShapes.Slab)
            return state.getValue(BlockStateProperties.SLAB_TYPE)==SlabType.DOUBLE ? base : (base+1)/2;
        if (state.getBlock() instanceof ArmorShapes.Stairs) {
            double volume=0;
            for (var box:state.getCollisionShape(level,pos).toAabbs())
                volume+=box.getXsize()*box.getYsize()*box.getZsize();
            return Math.max(1,(int)Math.ceil(base*volume));
        }
        return base;
    }

    private static Result strike(ServerLevel level, ServerPlayer pilot, Impact impact,
                                 LinkedHashMap<Target, Damage> damage, long now, BlockPos pos, int points, Outcome result) {
        boolean primary = pos.equals(impact.target().cell());
        UUID hull = impact.target().hull();
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) return Result.STOP;
        var state = level.getBlockState(pos);
        if (primary && state != impact.original()) return Result.STOP;
        if (state.isAir()) return Result.AIR;
        // Never fan out into arbitrary inventories, territory infrastructure or another ship.
        if ((!primary && ((state.hasBlockEntity() && !(hull!=null && machinery(state))
                && !(AirTdm.arena(level) && state.is(ModBlocks.SHIP_COCKPIT.get()))) || !state.getFluidState().isEmpty()))
                || state.is(ModBlocks.VEHICLE_CORE.get()) || state.is(ModBlocks.PRISON_INTAKE.get())
                || !Objects.equals(hull, LunarShips.shipAtBacking(level, pos).orElse(null))) return Result.STOP;
        BlockPos world = primary ? impact.worldCell() : pos;
        if (!primary && hull != null) {
            var projected = LunarShips.projectBacking(level, Vec3.atCenterOf(pos)).orElse(null);
            if (projected == null) return Result.STOP;
            world = BlockPos.containing(projected);
        }
        if (!level.getWorldBorder().isWithinBounds(world)
                || level.getServer().isUnderSpawnProtection(level, world, pilot)) return Result.STOP;
        var source = WorldMutationGuard.fromEntity(pilot);
        if (!source.attributable()) return Result.STOP;
        var nations = NationSavedData.get(level.getServer());
        var nation = nations.nationIdFor(pilot.getUUID()).orElse(null);
        if (impact.automatedTerrain()) {
            var owner = TerritorySavedData.get(level.getServer()).controllingNation(
                    level.getServer(), level.dimension().location(), pos).orElse(null);
            if (owner != null && !TurretCombat.hostile(nation, owner, nations.relation(nation, owner))) return Result.STOP;
            if (state.getBlock() instanceof TurretDisplayBlock) return Result.STOP;
        }
        var attack = new SiegeService.AttackAttribution(nation, pilot.getUUID(), "chain_gun");
        if (SiegeService.blocksTerrainAttack(attack, level, pos)
                || impact.target().hull() != null && SiegeService.blocksTerrainAttack(attack, level, world)) return Result.STOP;

        if (state.is(ModBlocks.TERRITORY_CORE.get())) {
            if (primary && impact.wear() != BlockWear.MALFUNCTION && hull == null)
                IslandSiegeBattle.hitFortification(level, pos, nation, points);
            return Result.STOP;
        }
        int durability = durability(state,level,pos);
        if (durability == 0) return Result.STOP;
        var target = new Target(pos, hull);
        var earlier = damage.get(target);
        int prior = earlier != null && earlier.original() == state ? earlier.points() : 0;
        if (points < durability - prior) {
            damage.putLast(target, new Damage(state, prior + points, now));
            return Result.DAMAGED;
        }

        damage.remove(target);
        try (var ignored = ActionContext.push(source)) {
            var replacement = state.getFluidState().createLegacyBlock();
            if (!WorldMutationGuard.allowsMutation(level, pos, replacement)) return Result.STOP;
            var broken = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, pilot));
            if (broken.isCanceled() || level.getBlockState(pos) != state) return Result.STOP;
            if (!level.destroyBlock(pos, false, pilot)) return Result.STOP;
        }
        result.broken++;
        result.extent=Math.max(result.extent,Math.sqrt(pos.distSqr(impact.target().cell())));
        result.machinery |= machinery(state);
        return Result.BROKEN;
    }
}
