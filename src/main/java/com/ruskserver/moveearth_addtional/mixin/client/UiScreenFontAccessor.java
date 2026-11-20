package com.ruskserver.moveearth_addtional.mixin.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(Screen.class)
public interface UiScreenFontAccessor {
    @Accessor("font") void moveearth$setFont(Font font);
}
