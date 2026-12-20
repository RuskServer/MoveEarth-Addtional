package com.ruskserver.lunar.mixin.block;

import java.util.List;
import java.util.function.Predicate;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(HopperBlockEntity.class)
abstract class ShipHopperMixin {
    @Redirect(method = "getItemsAtAndAbove",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> shipHopperItems(
        Level level, Class<T> type, AABB box, Predicate<? super T> predicate) {
        var visible = ShipyardCircuit.visibleEntities(level, type, box, predicate);
        return visible == null ? level.getEntitiesOfClass(type, box, predicate) : visible;
    }
}
