package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.inventory.FieldKitDisplay;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GunSmithTableScreen.class, remap = false)
abstract class FieldAmmoInfoMixin {
    @Inject(method = "renderPackInfo", at = @At("HEAD"), cancellable = true)
    private void moveearth$ammoInfo(GuiGraphics graphics, RecipeHolder<GunSmithTableRecipe> recipe, CallbackInfo ci) {
        var output = recipe.value().getOutput();
        if (!(output.getItem() instanceof IAmmo)) return;
        var screen = (GunSmithTableScreen)(Object)this;
        graphics.drawString(Minecraft.getInstance().font, FieldKitDisplay.damageLabel(output),
                screen.getGuiLeft() + 6, screen.getGuiTop() + 122, 0xff363636, false);
        ci.cancel();
    }
}
