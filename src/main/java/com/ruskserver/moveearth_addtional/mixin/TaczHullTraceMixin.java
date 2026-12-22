package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.lunar.api.LunarShips;
import com.tacz.guns.util.block.BlockRayTrace;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/**
 * TaCZ bullets stop on Lunar hulls the same way the mod's own cannons do. The TaCZ trace only
 * sees the vanilla level (and Sable sub-levels when that mod is present), while Lunar hulls live
 * in backing plots and are drawn through a pose, so the segment is clipped against the hulls
 * separately and the nearer hit wins. The hit keeps the backing block position so downstream
 * block-state lookups and events address the real block, and the world-space point so the
 * bullet's end position, entity trace and effects all stay on the visible hull.
 */
@Mixin(value = BlockRayTrace.class, remap = false)
abstract class TaczHullTraceMixin {
    @Inject(method = "rayTraceBlocks", at = @At("RETURN"), cancellable = true)
    private static void moveearth$clipHulls(Level level, ClipContext context,
                                            CallbackInfoReturnable<BlockHitResult> cir) {
        if (!(level instanceof ServerLevel server)) return;
        var hull = LunarShips.clipHulls(server, context.getFrom(), context.getTo(), Set.of()).orElse(null);
        if (hull == null) return;
        BlockHitResult current = cir.getReturnValue();
        Vec3 from = context.getFrom();
        if (current.getType() != HitResult.Type.MISS
                && from.distanceToSqr(current.getLocation()) <= from.distanceToSqr(hull.point())) return;
        var backing = LunarShips.backingBlock(server, hull.ship(), hull.localBlock());
        if (backing.isEmpty()) return;
        Vec3 normal = hull.normal();
        cir.setReturnValue(new BlockHitResult(hull.point(),
                Direction.getNearest(normal.x, normal.y, normal.z), backing.get(), false));
    }
}
