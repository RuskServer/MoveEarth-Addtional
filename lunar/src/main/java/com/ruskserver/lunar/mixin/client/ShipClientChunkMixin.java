package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipClientChunks;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
abstract class ShipClientChunkMixin {
    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;",
        at = @At("RETURN"), cancellable = true)
    private void shipChunk(int x, int z, ChunkStatus status, boolean required, CallbackInfoReturnable<LevelChunk> result) {
        LevelChunk actual = result.getReturnValue();
        if (actual != null && !(actual instanceof net.minecraft.world.level.chunk.EmptyLevelChunk)) return;
        LevelChunk backing = ShipClientChunks.lookup((ClientChunkCache) (Object) this, x, z);
        if (backing != null) result.setReturnValue(backing);
    }
}
