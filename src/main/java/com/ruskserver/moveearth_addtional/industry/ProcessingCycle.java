package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.level.block.entity.BlockEntity;

/** Allocation-free step for discrete recipes. Machines commit costs and results at their own boundaries. */
final class ProcessingCycle {
    private ProcessingCycle() {}

    static <T extends BlockEntity & ClockHost> int advance(T machine, String operation, int skill,
            int progress, int duration, int budget, MachineDrive accelerator) {
        if (budget <= 0 || progress >= duration) return 0;
        MachineTracking.processing(machine, operation, true, progress > 0);
        int ordinary = budget >= 2 ? MachineTracking.advance(machine, skill, progress, duration) : 1;
        return work(machine.productionClock(), ordinary, duration - progress, budget, accelerator);
    }

    static int work(ProductionClock clock, int ordinary, int remaining, int budget, MachineDrive accelerator) {
        int limit = Math.min(remaining, budget);
        if (limit <= 0) return 0;
        if (accelerator != null) {
            accelerator.batchRisk = Math.max(accelerator.batchRisk, accelerator.mechanicalRisk());
            ordinary += accelerator.extraSteps(limit - ordinary);
        }
        return clock.advance(ordinary, limit);
    }

    static <T extends BlockEntity & ClockHost> void tickClock(T machine, boolean productive) {
        var clock = machine.productionClock();
        if (clock == null) return;
        if (productive) clock.worked(ProductionClock.running(machine.getLevel().getServer()));
        else clock.pause(machine);
    }
}
