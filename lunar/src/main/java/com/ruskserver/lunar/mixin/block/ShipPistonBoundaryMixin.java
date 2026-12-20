package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.PistonPolicy;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonStructureResolver.class)
public abstract class ShipPistonBoundaryMixin {
    @Shadow @Final private Level level;
    @Shadow @Final private BlockPos pistonPos;
    @Shadow @Final private BlockPos startPos;

    @Shadow public abstract Direction getPushDirection();
    @Shadow public abstract List<BlockPos> getToPush();
    @Shadow public abstract List<BlockPos> getToDestroy();

    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
    private void lunar$enforceBackingBoundary(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        boolean allowed = PistonPolicy.allow(
                true,
                this.level,
                this.pistonPos,
                this.startPos,
                this.getPushDirection(),
                this.getToPush(),
                this.getToDestroy()
        );
        if (!allowed) {
            cir.setReturnValue(false);
        }
    }
}
