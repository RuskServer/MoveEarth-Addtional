package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MineshaftStructure.class)
abstract class SkyMineshaftMixin {
    @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void moveearth$placeInSkyRock(Structure.GenerationContext context,
                                          CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        var generator = context.chunkGenerator();
        if (!SkyIslandDensity.isAmplified(generator) || cir.getReturnValue().isEmpty()) return;
        var stub = cir.getReturnValue().orElseThrow();
        var pieces = stub.getPiecesBuilder();
        var bounds = pieces.getBoundingBox();
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        for (int cz = bounds.minZ()>>4; cz <= bounds.maxZ()>>4; cz++) {
            for (int cx = bounds.minX()>>4; cx <= bounds.maxX()>>4; cx++) {
                if (SkyIslandDensity.isProtectedPad(cx*16+8,cz*16+8)) {
                    cir.setReturnValue(Optional.empty());
                    return;
                }
            }
        }

        var height = context.heightAccessor();
        var state = context.randomState();
        int surface = generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,height,state);
        if (surface < 0) {
            cir.setReturnValue(Optional.empty());
            return;
        }
        NoiseColumn center = generator.getBaseColumn(x,z,height,state);
        NoiseColumn west = generator.getBaseColumn(x-12,z,height,state);
        NoiseColumn east = generator.getBaseColumn(x+12,z,height,state);
        NoiseColumn north = generator.getBaseColumn(x,z-12,height,state);
        NoiseColumn south = generator.getBaseColumn(x,z+12,height,state);
        int middle = bounds.getCenter().getY();
        for (int target = surface-17; target >= surface-45 && target > height.getMinBuildHeight()+12; target -= 4) {
            if (!center.getBlock(target-4).isSolid() || !center.getBlock(target+6).isSolid()) continue;
            int supported = (west.getBlock(target-3).isSolid() ? 1 : 0) + (east.getBlock(target-3).isSolid() ? 1 : 0)
                + (north.getBlock(target-3).isSolid() ? 1 : 0) + (south.getBlock(target-3).isSolid() ? 1 : 0);
            if (supported < 3) continue;
            int dy = target-middle;
            pieces.offsetPiecesVertically(dy);
            cir.setReturnValue(Optional.of(new Structure.GenerationStub(stub.position().offset(0,dy,0),Either.right(pieces))));
            return;
        }
        cir.setReturnValue(Optional.empty());
    }
}
