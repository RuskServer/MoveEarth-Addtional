package com.ruskserver.moveearth_addtional.mixin.paintings;

import com.ruskserver.moveearth_addtional.compat.paintings.PaintingUploadGate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/** Shared registration entry point used by the painting screen and easels since 0.8.0. */
@Pseudo
@Mixin(targets = "net.conczin.immersive_paintings.PaintingRegistration", remap = false)
public abstract class PaintingRegistrationMixin {
    private static final String REGISTER = "register(Lnet/minecraft/server/level/ServerPlayer;Ljava/awt/image/BufferedImage;"
            + "Lnet/conczin/immersive_paintings/Painting;Ljava/util/function/Consumer;)Lnet/minecraft/resources/ResourceLocation;";

    @Inject(method = REGISTER, at = @At("HEAD"), cancellable = true, remap = false)
    private static void moveearth$gateUpload(ServerPlayer player, BufferedImage image, @Coerce Object painting,
                                             Consumer<String> onError, CallbackInfoReturnable<ResourceLocation> result) {
        String refusal = PaintingUploadGate.refusal(player);
        if (refusal != null) {
            onError.accept(refusal);
            result.setReturnValue(null);
        }
    }

    @Inject(method = REGISTER, at = @At("RETURN"), remap = false)
    private static void moveearth$countUpload(ServerPlayer player, BufferedImage image, @Coerce Object painting,
                                              Consumer<String> onError, CallbackInfoReturnable<ResourceLocation> result) {
        if (result.getReturnValue() != null) PaintingUploadGate.uploaded(player);
    }
}
