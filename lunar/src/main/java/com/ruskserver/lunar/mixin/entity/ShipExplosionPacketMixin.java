package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;

@Mixin(ServerLevel.class)
abstract class ShipExplosionPacketMixin {
    @Redirect(method = "explode", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Explosion;getToBlow()Ljava/util/List;"))
    private List<BlockPos> visibleExplosionBlocks(Explosion explosion) {
        var blocks = explosion.getToBlow();
        if (!(explosion.getDirectSourceEntity() instanceof PrimedTnt)) return blocks;
        var level = (ServerLevel) (Object) this;
        // The native explosion packet stores offsets as signed bytes. Ship layouts synchronize separately.
        List<BlockPos> visible = null;
        int index = 0;
        for (BlockPos pos : blocks) {
            if (ShipyardCircuit.isStoredCell(level, pos)) {
                if (visible == null) visible = new ArrayList<>(blocks.subList(0, index));
            } else if (visible != null) {
                visible.add(pos);
            }
            index++;
        }
        return visible == null ? blocks : visible;
    }
}
