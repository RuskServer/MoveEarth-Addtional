package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.server.level.ServerPlayer;

/** Applies anti-abuse limits, persists awards and gives concise player feedback. */
public final class JobService {
    public static final JobService INSTANCE = new JobService();
    private final JobRateLimiter rateLimiter = new JobRateLimiter();

    private JobService() {
    }

    public void awardBlockBreak(ServerPlayer player, JobDefinition definition, double baseXp) {
        awardAction(player, definition, baseXp, "farmer".equals(definition.id().getPath()) ? "収穫" : "採掘");
    }

    public void awardAction(ServerPlayer player, JobDefinition definition, double baseXp, String action) {
        if (com.ruskserver.moveearth_addtional.shipyard.ShipyardService.inDesign(player)) return;
        JobProgressSavedData data = JobProgressSavedData.get(player.getServer());
        if (!data.isActive(player.getUUID(), definition.id())) {
            return;
        }
        if (!com.ruskserver.moveearth_addtional.economy.EarningEligibility.mayEarnWithNotice(player)) {
            return;
        }
        double xp = rateLimiter.apply(player.getUUID(), definition.id(), baseXp, player.serverLevel().getGameTime());
        JobProgressSavedData.AwardResult result = data.award(player.getUUID(), definition, xp,
                player.getServer().overworld().getGameTime());
        if (result.awardedXp() <= 0) {
            return;
        }

        com.ruskserver.moveearth_addtional.analytics.collector.AnalyticsCollectorManager.INSTANCE.recordJobsXp(player, result.awardedXp());

        // The nation's tax comes out of the award itself; see NationTaxPolicy.
        java.util.UUID nationId = com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(player.getServer())
                .nationIdFor(player.getUUID()).orElse(null);
        int taxPercent = com.ruskserver.moveearth_addtional.s2.nation.NationTaxSavedData.get(player.getServer())
                .percent(nationId);
        EconomyLedgerSavedData.JobIncomeSnapshot income = EconomyLedgerSavedData.get(player.getServer())
                .awardJobIncome(player.getUUID(), result.awardedXp(), System.currentTimeMillis(), nationId, taxPercent);

        int job = SkillCatalog.JOBS.indexOf(definition.id());
        if (job >= 0 && player.connection.hasChannel(SkillPackets.Gain.TYPE)) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new SkillPackets.Gain(job, action.length() > 64 ? "製作" : action, result.awardedXp()));
        } else {
            showLegacyBar(player, definition, data, result, income);
        }

        if (result.leveledUp()) {
            celebrate(player, definition, result);
        }
    }

    private void showLegacyBar(ServerPlayer player, JobDefinition definition, JobProgressSavedData data,
                               JobProgressSavedData.AwardResult result, EconomyLedgerSavedData.JobIncomeSnapshot income) {
        JobProgressSavedData.ProgressSnapshot progress = data.snapshot(player.getUUID())
                .progress(definition.id());
        JobProgressBossBar.show(player, definition, progress, result.awardedXp(), income.justEarned(),
                income.justTaxed());

    }

    private void celebrate(ServerPlayer player, JobDefinition definition, JobProgressSavedData.AwardResult result) {
        int points = SkillCatalog.budget(result.newLevel()) - SkillCatalog.budget(result.oldLevel());
        com.ruskserver.moveearth_addtional.s2.technology.ProgressCelebrations.job(player,
                definition.displayName(), result.oldLevel(), result.newLevel(), points, result.newLevel() >= definition.maxLevel());
        var message = points > 0
                ? net.minecraft.network.chat.Component.translatable("moveearth.progress.job_levelup_sp",
                        definition.displayName(), result.newLevel(), points)
                : net.minecraft.network.chat.Component.translatable("moveearth.progress.job_levelup",
                        definition.displayName(), result.newLevel());
        player.sendSystemMessage(MoveEarthMessage.success(message));
    }

    public void clearTransientState() {
        rateLimiter.clear();
    }
}
