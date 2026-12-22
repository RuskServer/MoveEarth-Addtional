package com.ruskserver.lunar.client;

import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.fml.ModList;

final class SodiumSprites {
    private static final boolean LOADED = ModList.get().isLoaded("sodium");
    private static Activator activator = LOADED ? findApi() : null;

    private SodiumSprites() {}

    static ShipBlockMeshes.Capture newCapture() {
        if (LOADED) {
            try { return SodiumHullCapture.create(); }
            catch (LinkageError unavailable) { /* Older Sodium without the writer API. */ }
        }
        return new ShipBlockMeshes.Capture();
    }

    static boolean tracksVisibility() {
        return LOADED;
    }

    static boolean markVisible(List<TextureAtlasSprite> sprites) {
        if (sprites.isEmpty() || !LOADED) return true;
        var api = activator;
        if (api == null) return false;
        try {
            for (var sprite : sprites) api.method().invoke(api.service(), sprite);
            return true;
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            activator = null;
            return false;
        }
    }

    private static Activator findApi() {
        try {
            Class<?> api = Class.forName("net.caffeinemc.mods.sodium.api.texture.SpriteUtil");
            return new Activator(api.getField("INSTANCE").get(null), api.getMethod("markSpriteActive", TextureAtlasSprite.class));
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    private record Activator(Object service, Method method) {}
}
