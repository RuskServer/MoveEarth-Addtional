package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.physics.TerrainSections;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class TerrainSectionMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void guardBackingWrites(BlockPos pos, BlockState state, boolean moving,
                                         CallbackInfoReturnable<BlockState> result) {
        LevelChunk chunk = (LevelChunk) (Object) this;
        if (chunk.getLevel() instanceof ServerLevel level
            && (!ShipyardCircuit.allowsInitialWrite(level, pos, state)
                || !ShipyardCircuit.allowsBackingGrowth(level, chunk, pos, state))) {
            result.setReturnValue(null);
        }
    }

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void invalidateShipTerrain(BlockPos pos, BlockState state, boolean moving,
                                       CallbackInfoReturnable<BlockState> result) {
        LevelChunk chunk = (LevelChunk) (Object) this;
        if (result.getReturnValue() != null && chunk.getLevel() instanceof ServerLevel level) {
            ShipyardCircuit.changed(level, pos);
            if (level.getServer().isSameThread()) {
                TerrainSections.invalidate(level, pos);
            } else {
                BlockPos changed = pos.immutable();
                level.getServer().execute(() -> TerrainSections.invalidate(level, changed));
            }
        }
    }
}
