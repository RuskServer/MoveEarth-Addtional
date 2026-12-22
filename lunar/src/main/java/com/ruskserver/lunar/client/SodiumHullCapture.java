package com.ruskserver.lunar.client;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import static com.mojang.blaze3d.vertex.VertexFormatElement.*;

/** Loaded only with Sodium. Read the supplied layout, including extended entity formats. */
final class SodiumHullCapture extends ShipBlockMeshes.Capture implements VertexBufferWriter {
    // Keep verification of the optional interface inside this class.
    static ShipBlockMeshes.Capture create() { return new SodiumHullCapture(); }

    public boolean canUseIntrinsics(VertexFormat format) {
        return format.contains(POSITION) && format.contains(COLOR) && format.contains(UV0)
                && format.contains(UV2) && format.contains(NORMAL);
    }

    @Override
    public void push(MemoryStack stack, long ptr, int count, VertexFormat format) {
        if (!canUseIntrinsics(format)) throw new IllegalArgumentException("Missing hull vertex attributes");
        int xyz = format.getOffset(POSITION), rgba = format.getOffset(COLOR), uv = format.getOffset(UV0);
        int overlay = format.contains(UV1) ? format.getOffset(UV1) : -1;
        int light = format.getOffset(UV2), normal = format.getOffset(NORMAL);
        for (int i = 0; i < count; i++, ptr += format.getVertexSize()) {
            long p = ptr + xyz, c = ptr + rgba, n = ptr + normal;
            addVertex(MemoryUtil.memGetFloat(p), MemoryUtil.memGetFloat(p + 4), MemoryUtil.memGetFloat(p + 8));
            setColor(MemoryUtil.memGetByte(c) & 255, MemoryUtil.memGetByte(c + 1) & 255,
                    MemoryUtil.memGetByte(c + 2) & 255, MemoryUtil.memGetByte(c + 3) & 255);
            setUv(MemoryUtil.memGetFloat(ptr + uv), MemoryUtil.memGetFloat(ptr + uv + 4));
            int packed = overlay < 0 ? OverlayTexture.NO_OVERLAY : MemoryUtil.memGetInt(ptr + overlay);
            setUv1(packed & 65535, packed >>> 16);
            int lum = MemoryUtil.memGetInt(ptr + light);
            setUv2(lum & 65535, lum >>> 16);
            setNormal(MemoryUtil.memGetByte(n) / 127f, MemoryUtil.memGetByte(n + 1) / 127f,
                    MemoryUtil.memGetByte(n + 2) / 127f);
        }
    }
}
