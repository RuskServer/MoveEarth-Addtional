package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorRoutes;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class WorldChunkStateMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void moveearth$notifyChangedBlock(BlockPos pos, BlockState state, boolean moving,
                                          CallbackInfoReturnable<BlockState> result) {
        var chunk = (LevelChunk) (Object) this;
        if (result.getReturnValue() != null && chunk.getLevel() instanceof ServerLevel level) {
            WorldMapTerrain.chunkChanged(level, chunk);
            ConveyorRoutes.blockChanged(level, pos);
        }
    }
}
