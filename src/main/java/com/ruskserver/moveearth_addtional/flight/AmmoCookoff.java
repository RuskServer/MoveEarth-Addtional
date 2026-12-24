package com.ruskserver.moveearth_addtional.flight;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

record AmmoCookoff(BlockPos origin, Vec3 world, int power) {
    static final int LIMIT = 16;
    enum Source {
        MAGAZINE(20), READY(60), HOIST(40);
        final int chance;
        Source(int chance) { this.chance = chance; }
        boolean ignites(double load, int roll) { return load > 0 && roll < chance; }
    }

    static double load(int bore, int count, AmmunitionDesign.Kind kind) {
        return count * (bore / 100.) * switch (kind) {
            case PIERCING -> .65;
            case STANDARD -> 1;
            case BURST -> 1.6;
        };
    }

    private static double load(ItemStack stack) {
        int bore = AmmoStore.caliber(stack);
        return bore == 0 ? 0 : load(bore, stack.getCount(),
                AmmunitionDesign.kindOf(AmmunitionDesign.fromRounds(stack)));
    }

    static int strength(double load) {
        return load <= 0 ? 0 : Math.min(120, 18 + (int)(26 * Math.sqrt(load)));
    }

    static AmmoCookoff roll(ServerLevel level, BlockEntity source, BlockPos world) {
        double load = 0;
        Source type;
        if (source instanceof AmmoStore store) {
            type = store.ready ? Source.READY : Source.MAGAZINE;
            for (int i = 0; i < store.racks.getContainerSize(); i++) load += load(store.racks.getItem(i));
        } else if (source instanceof ShellHoist lift) {
            type = Source.HOIST;
            load = load(lift.cargo());
        } else return null;
        if (load <= 0 || !type.ignites(load, level.random.nextInt(100))) return null;
        return new AmmoCookoff(source.getBlockPos(), world.getCenter(), strength(load));
    }

    void effects(ServerLevel level) {
        level.sendParticles(power >= 65 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION,
                world.x, world.y, world.z, 1, 0, 0, 0, 0);
        level.playSound(null, world.x, world.y, world.z, SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.BLOCKS, 1 + power / 60f, 1.2f - power / 240f);
    }

    // Only follow shortest outward paths. No wrapping back behind a bulkhead.
    void spread(BlockWear.Strike hit) {
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(origin);
        while (!queue.isEmpty()) {
            var cell = queue.removeFirst();
            int distance = cell.distManhattan(origin);
            int points = power - distance * 30;
            if (points <= 0) continue;
            for (Direction dir : Direction.values()) {
                var next = cell.relative(dir);
                if (next.distManhattan(origin) <= distance || !seen.add(next)) continue;
                var result = hit.hit(next, points);
                if (result == BlockWear.Result.AIR || result == BlockWear.Result.BROKEN) queue.add(next);
            }
        }
    }
}
