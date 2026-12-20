package com.ruskserver.moveearth_addtional.mixin.paintings;

import com.ruskserver.moveearth_addtional.compat.paintings.PaintingUploadGate;
import net.conczin.immersive_paintings.network.NetworkHandler;
import net.conczin.immersive_paintings.network.payload.s2c.PaintingRegisterErrorPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.awt.image.BufferedImage;
import java.util.Optional;

/** Registration entry point used by Immersive Paintings versions before 0.8.0. */
@Pseudo
@Mixin(targets = "net.conczin.immersive_paintings.network.payload.c2s.PaintingRegisterPayload", remap = false)
public abstract class PaintingUploadLimitMixin {
    private static final String HANDLE = "handle(Lnet/minecraft/world/entity/player/Player;Ljava/awt/image/BufferedImage;"
            + "Lnet/conczin/immersive_paintings/Painting;)Lnet/minecraft/resources/ResourceLocation;";

    @Inject(method = HANDLE, at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void moveearth$gateUpload(Player player, BufferedImage image, @Coerce Object painting,
                                             CallbackInfoReturnable<ResourceLocation> cir) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        String refusal = PaintingUploadGate.refusal(serverPlayer);
        if (refusal == null) return;
        NetworkHandler.sendToClient(serverPlayer, new PaintingRegisterErrorPayload(Optional.empty(), refusal));
        cir.setReturnValue(null);
    }

    @Inject(method = HANDLE, at = @At("RETURN"), remap = false, require = 0, expect = 0)
    private static void moveearth$countUpload(Player player, BufferedImage image, @Coerce Object painting,
                                              CallbackInfoReturnable<ResourceLocation> cir) {
        if (cir.getReturnValue() != null && player instanceof ServerPlayer serverPlayer) {
            PaintingUploadGate.uploaded(serverPlayer);
        }
    }
}
