package com.ruskserver.lunar.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** 3D lightmap volume around the camera for smooth world-to-ship lighting interpolation. */
final class ShipLightVolume {
    static final int SIZE_X = 48;
    static final int SIZE_Y = 32;
    static final int SIZE_Z = 48;
    private static final int UPDATE_INTERVAL_TICKS = 4;

    private static int textureId = -1;
    private static ByteBuffer uploadBuffer;
    private static int originX;
    private static int originY;
    private static int originZ;
    private static long lastUpdateTick = Long.MIN_VALUE;
    private static ClientLevel lastLevel;
    private static boolean valid;

    private ShipLightVolume() {}

    static void update(ClientLevel level, Vec3 cameraPos, long gameTime) {
        if (level == null) {
            valid = false;
            return;
        }
        int targetX = (int) Math.floor(cameraPos.x) - SIZE_X / 2;
        int targetY = (int) Math.floor(cameraPos.y) - SIZE_Y / 2;
        int targetZ = (int) Math.floor(cameraPos.z) - SIZE_Z / 2;

        boolean movedFar = Math.abs(targetX - originX) >= 4
                || Math.abs(targetY - originY) >= 4
                || Math.abs(targetZ - originZ) >= 4;
        if (valid && lastLevel == level && !movedFar
                && Math.abs(gameTime - lastUpdateTick) < UPDATE_INTERVAL_TICKS) {
            return;
        }

        originX = targetX;
        originY = targetY;
        originZ = targetZ;
        lastLevel = level;
        lastUpdateTick = gameTime;

        if (uploadBuffer == null) {
            uploadBuffer = BufferUtils.createByteBuffer(SIZE_X * SIZE_Y * SIZE_Z * 2);
        }
        uploadBuffer.clear();

        var mutable = new BlockPos.MutableBlockPos();
        for (int z = 0; z < SIZE_Z; z++) {
            int wz = originZ + z;
            for (int y = 0; y < SIZE_Y; y++) {
                int wy = originY + y;
                for (int x = 0; x < SIZE_X; x++) {
                    mutable.set(originX + x, wy, wz);
                    int blockLight = level.getBrightness(LightLayer.BLOCK, mutable);
                    int skyLight = level.getBrightness(LightLayer.SKY, mutable);
                    uploadBuffer.put((byte) (blockLight * 17));
                    uploadBuffer.put((byte) (skyLight * 17));
                }
            }
        }
        uploadBuffer.flip();

        int previous = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
        try {
            if (textureId == -1) {
                textureId = GL11.glGenTextures();
                GL11.glBindTexture(GL12.GL_TEXTURE_3D, textureId);
                GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
                GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL30.GL_RG8, SIZE_X, SIZE_Y, SIZE_Z,
                        0, GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, uploadBuffer);
            } else {
                GL11.glBindTexture(GL12.GL_TEXTURE_3D, textureId);
                GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, 0, SIZE_X, SIZE_Y, SIZE_Z,
                        GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, uploadBuffer);
            }
        } finally {
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, previous);
        }
        valid = true;
    }

    static boolean isValid() {
        return valid && textureId != -1;
    }

    static int originX() { return originX; }
    static int originY() { return originY; }
    static int originZ() { return originZ; }

    static int bind(int unit) {
        int active = GlStateManager._getActiveTexture();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
        int previous = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, isValid() ? textureId : 0);
        RenderSystem.activeTexture(active);
        return previous;
    }

    static void restore(int unit, int previous) {
        int active = GlStateManager._getActiveTexture();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, previous);
        RenderSystem.activeTexture(active);
    }

    static void clear() {
        valid = false;
        lastLevel = null;
        if (textureId != -1) {
            GL11.glDeleteTextures(textureId);
            textureId = -1;
        }
    }
}
