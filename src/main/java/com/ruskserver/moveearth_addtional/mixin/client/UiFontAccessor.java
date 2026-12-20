package com.ruskserver.moveearth_addtional.mixin.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(Font.class)
public interface UiFontAccessor {
    @Mutable @Accessor("splitter") void moveearth$setSplitter(StringSplitter splitter);
    @Invoker("getFontSet") FontSet moveearth$getFontSet(ResourceLocation id);
}
