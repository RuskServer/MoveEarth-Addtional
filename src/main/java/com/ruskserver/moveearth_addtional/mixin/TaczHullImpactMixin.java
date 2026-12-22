package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.lunar.api.LunarShips;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Set;

/**
 * Stops TaCZ bullets on Lunar hulls at the impact call itself. Both the vanilla bullet tick and
 * TaCZ Tweaks' raytracer (which cancels onBulletTick right after the block trace and runs its own
 * BulletHandler inside the trace) end up calling EntityKineticBullet.onHitBlock, so swapping the
 * hit result here covers both paths. The segment is rebuilt from the bullet's position and delta
 * movement, which are untouched at this point in both paths.
 */
@Mixin(value = EntityKineticBullet.class, remap = false)
abstract class TaczHullImpactMixin {
    @ModifyVariable(method = "onHitBlock", at = @At("HEAD"), argsOnly = true)
    private BlockHitResult moveearth$stopOnHull(BlockHitResult value) {
        EntityKineticBullet self = (EntityKineticBullet) (Object) this;
        Vec3 start = self.position();
        if (self.isRemoved()) {
            // TaCZ Tweaks alpha.12 invokes onHitBlock twice for one block hit; the first impact
            // already discarded the bullet. Return a miss so the second call early-returns.
            return BlockHitResult.miss(start, Direction.UP, BlockPos.containing(start));
        }
        if (!(self.level() instanceof ServerLevel server)) return value;
        Vec3 end = start.add(self.getDeltaMovement());
        var hull = LunarShips.clipHulls(server, start, end, Set.of()).orElse(null);
        if (hull == null) return value;
        if (value.getType() != HitResult.Type.MISS
                && start.distanceToSqr(value.getLocation()) <= start.distanceToSqr(hull.point())) return value;
        var backing = LunarShips.backingBlock(server, hull.ship(), hull.localBlock());
        if (backing.isEmpty()) return value;
        Vec3 n = hull.normal();
        return new BlockHitResult(hull.point(),
                Direction.getNearest(n.x, n.y, n.z), backing.get(), false);
    }
}
