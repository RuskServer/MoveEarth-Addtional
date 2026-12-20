package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forwards every block update, including pure block entity data changes such as FramedBlocks
 * camo edits that keep the block state, to the backing circuit so mass caches invalidate.
 */
@Mixin(ServerChunkCache.class)
abstract class ShipContentUpdateMixin {
    @Inject(method = "blockChanged", at = @At("HEAD"))
    private void markBackingContent(BlockPos pos, CallbackInfo callback) {
        ServerChunkCache cache = (ServerChunkCache) (Object) this;
        if (cache.level instanceof ServerLevel level) ShipyardCircuit.changed(level, pos);
    }
}
