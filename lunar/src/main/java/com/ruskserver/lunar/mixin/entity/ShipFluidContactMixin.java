package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class ShipFluidContactMixin {
    @Shadow private FluidType forgeFluidTypeOnEyes;
    @Unique private ShipMotion.FluidQuery shipFluidQuery;

    @Inject(method = "updateFluidHeightAndDoFluidPushing()V", at = @At("RETURN"))
    private void applyShipFluids(CallbackInfo callback) {
        if (shipFluidQuery != null || !((Object) this instanceof Player player)) return;
        var query = ShipMotion.fluidQuery(player);
        if (query == null) return;
        shipFluidQuery = query;
        try {
            // The second pass reuses the vanilla sampler against the ship's fluid cells.
            player.updateFluidHeightAndDoFluidPushing();
        } finally {
            shipFluidQuery = null;
        }
    }

    @Inject(method = "setFluidTypeHeight", at = @At("HEAD"), cancellable = true)
    private void retainDeeperFluid(FluidType type, double height, CallbackInfo callback) {
        if (shipFluidQuery != null && ((Entity) (Object) this).getFluidTypeHeight(type) > height) callback.cancel();
    }

    @Inject(method = "updateFluidOnEyes", at = @At("RETURN"))
    private void immerseEyes(CallbackInfo callback) {
        if (!forgeFluidTypeOnEyes.isAir() || !((Object) this instanceof Player player)) return;
        var query = ShipMotion.fluidQuery(player);
        if (query != null) forgeFluidTypeOnEyes = query.atEye(player).getFluidType();
    }

    @Redirect(method = "updateFluidHeightAndDoFluidPushing()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private AABB shipFluidBounds(Entity entity) {
        return shipFluidQuery == null ? entity.getBoundingBox() : shipFluidQuery.bounds();
    }

    @Redirect(method = "updateFluidHeightAndDoFluidPushing()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState shipFluidState(Level level, BlockPos pos) {
        return shipFluidQuery == null ? level.getFluidState(pos) : shipFluidQuery.blocks().getFluidState(pos);
    }

    @Redirect(method = "updateFluidHeightAndDoFluidPushing()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getHeight(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float shipFluidHeight(FluidState state, BlockGetter level, BlockPos pos) {
        return state.getHeight(shipFluidQuery == null ? level : shipFluidQuery.blocks(), pos);
    }

    @Redirect(method = "updateFluidHeightAndDoFluidPushing()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getFlow(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 shipFluidFlow(FluidState state, BlockGetter level, BlockPos pos) {
        return shipFluidQuery == null ? state.getFlow(level, pos)
            : shipFluidQuery.flowToWorld(state.getFlow(shipFluidQuery.blocks(), pos));
    }
}
