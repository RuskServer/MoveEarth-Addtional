package com.ruskserver.moveearth_addtional.flight;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GroundEffectsTest {
    @Test void groundVisualsRetainAnchorAndFullProfile() {
        var pos = new BlockPos(-40, 179, 72);
        var muzzle = Vec3.atCenterOf(pos);
        var round = new CannonEffectPackets.GunShot(muzzle, Direction.SOUTH, muzzle,
                muzzle.add(0, 1, 5), CannonShotProfile.from(CannonDesign.DEFAULT));
        var effects = new CannonEffectPackets.GroundEffects(new CannonEffectPackets.GunEffects(
                ResourceLocation.withDefaultNamespace("overworld"), pos, 0, List.of(round)));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            CannonEffectPackets.GroundEffects.CODEC.encode(buffer, effects);
            assertEquals(effects, CannonEffectPackets.GroundEffects.CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
