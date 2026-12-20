package com.ruskserver.lunar.mixin.block;

import java.util.List;
import java.util.function.Predicate;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ContainerOpenersCounter.class)
abstract class ShipContainerOpenersMixin {
    @Redirect(method = "getPlayersWithContainerOpen", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Player> countVisibleViewers(Level level, EntityTypeTest<Entity, Player> playerType,
                                            AABB box, Predicate<? super Player> filter) {
        var visible = ShipyardCircuit.visibleEntities(level, Player.class, box, filter);
        return visible == null ? level.getEntities(playerType, box, filter) : visible;
    }
}
