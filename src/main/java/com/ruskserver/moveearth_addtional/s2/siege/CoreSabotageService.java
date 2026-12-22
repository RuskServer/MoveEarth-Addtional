package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.CompatEventHandler;
import com.ruskserver.moveearth_addtional.ModSounds;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryCoreHealthService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Physical, interruptible engineering alternative to bringing artillery into a breached core room. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class CoreSabotageService {
    private static final Map<UUID, Charge> CHARGES = new HashMap<>();
    private CoreSabotageService() { }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (!S2TerritoryConfig.coreSabotageEnabled()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || !event.getItemStack().is(ModItems.WELDING_TOOL.get())
                || !(event.getEntity() instanceof ServerPlayer player)) return;
        var core = TerritorySavedData.get(player.server).core(player.serverLevel().dimension().location(),
                event.getPos()).orElse(null);
        if (core == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Charge existing = CHARGES.get(core.id());
        if (friendly(player, core)) {
            if (existing != null && existing.armed && existing.defender == null && capable(player)) {
                existing.defender = player.getUUID();
                existing.defenderStart = player.position();
                existing.defuseTicks = 0;
                message(player, "defusing");
            }
            return;
        }
        if (existing != null) { message(player, "occupied"); return; }
        if (!capable(player) || !open(player.serverLevel()) || !validCore(player, core)
                || !nearAndLooking(player, core.pos(), player.position())) {
            message(player, "unavailable"); return;
        }
        if (!player.getOffhandItem().is(Items.TNT) || player.getOffhandItem().getCount() < 4) {
            message(player, "materials"); return;
        }
        if (SiegeService.recordAttack(player, player.serverLevel(), core.pos(), false).siege() == null) {
            message(player, "unavailable"); return;
        }
        if (CHARGES.values().stream().anyMatch(c -> c.attacker.equals(player.getUUID()))) {
            message(player, "occupied"); return;
        }
        CHARGES.put(core.id(), new Charge(core, player));
        message(player, "installing");
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var iterator = CHARGES.values().iterator();
        while (iterator.hasNext()) {
            Charge charge = iterator.next();
            ServerLevel level = event.getServer().getLevel(charge.dimension);
            ServerPlayer attacker = event.getServer().getPlayerList().getPlayer(charge.attacker);
            var core = level == null ? null : TerritorySavedData.get(event.getServer())
                    .core(level.dimension().location(), charge.pos).orElse(null);
            // Fail closed on disconnection, shutdown, changed ownership, sealed/unloaded core or truce.
            if (level == null || attacker == null || core == null || !core.id().equals(charge.coreId)
                    || !core.nationId().equals(charge.defendingNation) || !open(level)
                    || !level.hasChunkAt(charge.pos) || !validCore(attacker, core)
                    || !SiegeSavedData.get(event.getServer()).isCoreLocked(core.id())) {
                charge.bar.removeAllPlayers(); iterator.remove(); continue;
            }
            if (!charge.armed) {
                if (!capable(attacker) || !nearAndLooking(attacker, charge.pos, charge.start)
                        || !attacker.getOffhandItem().is(Items.TNT) || attacker.getOffhandItem().getCount() < 4) {
                    message(attacker, "cancelled"); charge.bar.removeAllPlayers(); iterator.remove(); continue;
                }
                charge.ticks++;
                if (charge.ticks >= CoreSabotageDisplayPolicy.INSTALL_TICKS) {
                    attacker.getOffhandItem().shrink(4);
                    charge.armed = true; charge.ticks = 0;
                    com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(attacker,
                            com.ruskserver.moveearth_addtional.advancement.ModCriteria.CORE_SABOTAGE_COMPLETED);
                }
            } else {
                ServerPlayer defender = charge.defender == null ? null
                        : event.getServer().getPlayerList().getPlayer(charge.defender);
                if (defender != null && friendly(defender, core) && capable(defender)
                        && defender.serverLevel() == level && nearAndLooking(defender, charge.pos, charge.defenderStart)) {
                    charge.defuseTicks++;
                    if (charge.defuseTicks >= CoreSabotageDisplayPolicy.DEFUSE_TICKS) {
                        com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(defender,
                                com.ruskserver.moveearth_addtional.advancement.ModCriteria.CORE_SABOTAGE_COMPLETED);
                        message(defender, "defused"); charge.bar.removeAllPlayers(); iterator.remove(); continue;
                    }
                } else { charge.defender = null; charge.defuseTicks = 0; }
                charge.ticks++;
                if (charge.ticks >= CoreSabotageDisplayPolicy.FUSE_TICKS) {
                    level.playSound(null, charge.pos, ModSounds.EXPLOSION_CHARGE.get(), SoundSource.BLOCKS, 2.6F, .95F);
                    level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, charge.pos.getX() + .5D,
                            charge.pos.getY() + .6D, charge.pos.getZ() + .5D, 1, 0, 0, 0, 0);
                    // Re-check attack eligibility at detonation, then use ordinary protection/scaling and fall handling.
                    if (SiegeService.recordAttack(attacker, level, charge.pos, false).siege() != null) {
                        var after = TerritoryCoreHealthService.damage(level, charge.pos,
                                Math.max(1, (int) Math.ceil(core.maximumHealth() * 0.2D)));
                        if (after != null && after.health() < core.health()) {
                            SiegeService.recordAttack(attacker, level, charge.pos, true);
                            com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(attacker,
                                    com.ruskserver.moveearth_addtional.advancement.ModCriteria.CORE_SABOTAGE_COMPLETED);
                        }
                    }
                    charge.bar.removeAllPlayers(); iterator.remove(); continue;
                }
            }
            updateBar(charge);
            int soundInterval = CoreSabotageDisplayPolicy.warningInterval(charge.armed, charge.ticks);
            if (charge.ticks % soundInterval == 0) {
                int fuseRemaining = CoreSabotageDisplayPolicy.remainingSeconds(
                        charge.ticks, CoreSabotageDisplayPolicy.FUSE_TICKS);
                float pitch = !charge.armed ? 0.7F : fuseRemaining <= 3 ? 1.8F
                        : fuseRemaining <= 10 ? 1.55F : 1.25F;
                level.playSound(null, charge.pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS,
                        2F, pitch);
            }
            if (charge.ticks % 20 == 0) {
                Set<ServerPlayer> viewers = new HashSet<>();
                for (ServerPlayer player : level.players()) {
                    if (player.distanceToSqr(charge.pos.getCenter()) <= 32 * 32) viewers.add(player);
                }
                for (ServerPlayer viewer : List.copyOf(charge.bar.getPlayers())) {
                    if (!viewers.contains(viewer)) charge.bar.removePlayer(viewer);
                }
                viewers.forEach(charge.bar::addPlayer);
            }
        }
    }

    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) return;
        CHARGES.values().removeIf(charge -> {
            if (player.getUUID().equals(charge.defender)) { charge.defender = null; charge.defuseTicks = 0; }
            if (!charge.armed && charge.attacker.equals(player.getUUID())) {
                charge.bar.removeAllPlayers(); message(player, "cancelled"); return true;
            }
            return false;
        });
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        CHARGES.values().forEach(charge -> charge.bar.removeAllPlayers());
        CHARGES.clear();
    }

    /** Crosshair guidance for {@code player} looking at {@code target}; NONE unless it is a territory core. */
    public static CoreSabotagePrompt prompt(ServerPlayer player, BlockPos target) {
        if (!S2TerritoryConfig.coreSabotageEnabled() || target == null) return CoreSabotagePrompt.NONE;
        var core = TerritorySavedData.get(player.server).core(player.serverLevel().dimension().location(), target)
                .orElse(null);
        if (core == null) return CoreSabotagePrompt.NONE;
        Charge existing = CHARGES.get(core.id());
        CoreSabotagePrompt.Charge charge = existing == null ? null : new CoreSabotagePrompt.Charge(
                existing.armed, existing.ticks, existing.attacker.equals(player.getUUID()),
                existing.defender != null, player.getUUID().equals(existing.defender), existing.defuseTicks);
        boolean friendly = friendly(player, core);
        var offhand = player.getOffhandItem();
        return CoreSabotagePrompt.decide(new CoreSabotagePrompt.Viewer(friendly, capable(player),
                        player.getMainHandItem().is(ModItems.WELDING_TOOL.get()),
                        player.distanceToSqr(core.pos().getCenter()) <= 16D,
                        offhand.is(Items.TNT) ? offhand.getCount() : 0),
                !friendly && open(player.serverLevel()) && validCore(player, core, false), charge);
    }

    /** Whether a charge is close enough that defenders without a welder still need guidance. */
    public static boolean nearCharge(ServerPlayer player) {
        for (Charge charge : CHARGES.values()) {
            if (charge.dimension.equals(player.serverLevel().dimension())
                    && player.distanceToSqr(charge.pos.getCenter()) <= 32 * 32) return true;
        }
        return false;
    }

    private static boolean open(ServerLevel level) {
        return S2TerritoryConfig.coreSabotageEnabled()
                && (!level.getServer().isDedicatedServer() || ServerSchedule.isOpenNow());
    }

    private static boolean capable(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !CompatEventHandler.isPlayerDown(player)
                && !PrisonerService.isMovementRestricted(player);
    }

    private static boolean friendly(ServerPlayer player, TerritorySavedData.CoreRecord core) {
        var nations = NationSavedData.get(player.server);
        var nation = nations.nationIdFor(player.getUUID()).orElse(null);
        return nation != null && (nation.equals(core.nationId()) || nations.isAllied(nation, core.nationId()));
    }

    private static boolean validCore(ServerPlayer player, TerritorySavedData.CoreRecord core) {
        return validCore(player, core, true);
    }

    /**
     * @param promptConsent whether an attack still needing war consent opens the consent prompt; false for
     *                      the crosshair prompt, which only looks and must not pop a modal every few seconds
     */
    private static boolean validCore(ServerPlayer player, TerritorySavedData.CoreRecord core, boolean promptConsent) {
        return player.serverLevel().dimension().location().equals(core.dimension())
                && core.state() == TerritorySavedData.CoreState.EXPOSED && core.health() > 0
                && !friendly(player, core)
                && !(promptConsent ? SiegeService.peaceTruceBlocks(player, player.serverLevel(), core.pos())
                : SiegeService.peaceTruceBlocksQuietly(player, player.serverLevel(), core.pos()))
                && !OfflineDefenseService.settlementProtected(player.serverLevel(), core.pos());
    }

    private static boolean nearAndLooking(ServerPlayer player, BlockPos pos, Vec3 start) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().is(ModItems.WELDING_TOOL.get())
                || player.position().distanceToSqr(start) > 0.25D
                || player.distanceToSqr(pos.getCenter()) > 16D) return false;
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(eye,
                eye.add(player.getLookAngle().scale(5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.moveearth_addtional.sabotage." + key), true);
    }

    private static void updateBar(Charge charge) {
        int phase = !charge.armed ? 0 : charge.defender != null ? 2 : 1;
        int seconds = CoreSabotageDisplayPolicy.remainingSeconds(charge.ticks,
                charge.armed ? CoreSabotageDisplayPolicy.FUSE_TICKS
                        : CoreSabotageDisplayPolicy.INSTALL_TICKS);
        int defuseSeconds = phase == 2 ? CoreSabotageDisplayPolicy.remainingSeconds(
                charge.defuseTicks, CoreSabotageDisplayPolicy.DEFUSE_TICKS) : -1;
        if (phase != charge.lastBarPhase) {
            charge.bar.setColor(phase == 0 ? BossEvent.BossBarColor.YELLOW
                    : phase == 2 ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED);
        }
        if (phase != charge.lastBarPhase || seconds != charge.lastBarSeconds
                || defuseSeconds != charge.lastDefuseSeconds) {
            charge.bar.setName(switch (phase) {
                case 0 -> Component.translatable("message.moveearth_addtional.sabotage.bar.installing", seconds);
                case 2 -> Component.translatable("message.moveearth_addtional.sabotage.bar.defusing",
                        defuseSeconds, seconds);
                default -> Component.translatable("message.moveearth_addtional.sabotage.bar.armed", seconds);
            });
            charge.lastBarPhase = phase;
            charge.lastBarSeconds = seconds;
            charge.lastDefuseSeconds = defuseSeconds;
        }
        charge.bar.setProgress(phase == 0
                ? Math.min(1F, charge.ticks / (float) CoreSabotageDisplayPolicy.INSTALL_TICKS)
                : phase == 2
                ? Math.min(1F, charge.defuseTicks / (float) CoreSabotageDisplayPolicy.DEFUSE_TICKS)
                : Math.max(0F, 1F - charge.ticks / (float) CoreSabotageDisplayPolicy.FUSE_TICKS));
    }

    private static final class Charge {
        final UUID coreId, defendingNation, attacker;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        final BlockPos pos;
        final Vec3 start;
        final ServerBossEvent bar = new ServerBossEvent(Component.translatable(
                "message.moveearth_addtional.sabotage.bar.installing", 20), BossEvent.BossBarColor.YELLOW,
                BossEvent.BossBarOverlay.PROGRESS);
        boolean armed;
        int ticks, defuseTicks;
        int lastBarPhase = -1, lastBarSeconds = -1, lastDefuseSeconds = -1;
        UUID defender;
        Vec3 defenderStart;
        Charge(TerritorySavedData.CoreRecord core, ServerPlayer player) {
            coreId = core.id(); defendingNation = core.nationId(); attacker = player.getUUID();
            dimension = player.serverLevel().dimension(); pos = core.pos().immutable(); start = player.position();
            bar.addPlayer(player); bar.setProgress(0F);
        }
    }
}
