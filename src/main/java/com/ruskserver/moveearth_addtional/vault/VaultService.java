package com.ruskserver.moveearth_addtional.vault;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.combat.CombatTagService;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class VaultService {
    private VaultService() {}

    static boolean canAccess(ServerPlayer player, BlockPos pos, int site) {
        ServerLevel level = player.serverLevel();
        return !(player instanceof FakePlayer) && player.isAlive() && !player.isSpectator()
                && level == player.server.overworld() && SkyIslandDensity.isSky(level)
                && VaultSites.at(pos.getX() >> 4, pos.getZ() >> 4, 0) == site
                && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= 36
                && !com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace.isOnVehicle(level,pos)
                && level.hasChunkAt(pos) && VaultSites.isVault(level.getBlockState(pos))
                && VaultSites.isVault(level.getBlockState(VaultSites.anchor(VaultSites.SITES.get(site))));
    }

    static boolean depositLocked(ServerPlayer player) {
        if (CombatTagService.isTagged(player)
                || VaultLedger.get(player.server).recentlyKilled(player.getUUID(), player.server.overworld().getGameTime())) return true;
        var nations = NationSavedData.get(player.server);
        var nation = nations.nationIdFor(player.getUUID()).orElse(null);
        var sieges = SiegeSavedData.get(player.server);
        if (!sieges.activeForPlayer(player.getUUID()).isEmpty()) return true;
        if (nation == null) return false;
        return sieges.isNationLocked(nation)
                || nations.nations().keySet().stream()
                    .anyMatch(other -> nations.relation(nation, other) == NationSavedData.DiplomacyRelation.HOSTILE);
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        int site = VaultSites.at(pos.getX() >> 4, pos.getZ() >> 4, 0);
        if (site < 0 || !canAccess(player,pos,site)) return;
        player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new VaultMenu(id, inv, player, pos, site),
                Component.translatable("block.moveearth_addtional.subspace_vault")));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer victim
                && com.ruskserver.moveearth_addtional.s2.combat.RealPlayers.attacker(event.getSource()) instanceof ServerPlayer killer
                && !killer.getUUID().equals(victim.getUUID())) {
            VaultLedger.get(killer.server).recordKill(killer.getUUID(),killer.server.overworld().getGameTime());
        }
    }

    @SubscribeEvent
    public static void generate(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % 20 != 0 || !SkyIslandDensity.isSky(server.overworld())) return;
        VaultPreparation.tick(server.overworld());
    }

    @SubscribeEvent
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && VaultSites.protects(level,event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void placeBlock(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (VaultSites.protects(level,event.getPos()) || event instanceof BlockEvent.EntityMultiPlaceEvent multi
                && multi.getReplacedBlockSnapshots().stream().anyMatch(snap -> VaultSites.protects(level,snap.getPos())))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosions(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) event.getAffectedBlocks().removeIf(pos -> VaultSites.protects(level,pos));
    }

    @SubscribeEvent
    public static void fluid(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && VaultSites.protects(level,event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void pistons(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var movement = event.getStructureHelper();
        if (movement == null || !movement.resolve()) return;
        if (movement.getToDestroy().stream().anyMatch(pos -> VaultSites.protects(level,pos))
                || movement.getToPush().stream().anyMatch(pos -> VaultSites.protects(level,pos)
                        || VaultSites.protects(level,pos.relative(movement.getPushDirection()))))
            event.setCanceled(true);
    }
}
