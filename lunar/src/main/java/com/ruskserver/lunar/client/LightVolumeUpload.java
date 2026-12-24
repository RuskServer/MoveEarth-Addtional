package com.ruskserver.lunar.client;

import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

/** Upload tightly packed RG8 regardless of the preceding renderer's pixel store state. */
final class LightVolumeUpload {
    private LightVolumeUpload() {}

    static void upload(boolean allocate, int width, int height, int depth, ByteBuffer pixels) {
        if (!pixels.isDirect() || pixels.remaining() != 2L * width * height * depth)
            throw new IllegalArgumentException("Invalid light volume buffer");
        int pbo = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int row = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int image = GL11.glGetInteger(GL12.GL_UNPACK_IMAGE_HEIGHT);
        int x = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int y = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int z = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_IMAGES);
        try {
            if (pbo != 0) GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            unpack(1, 0, 0, 0, 0, 0);
            if (allocate) {
                GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL30.GL_RG8, width, height, depth,
                        0, GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, pixels);
            } else {
                GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, 0, width, height, depth,
                        GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, pixels);
            }
        } finally {
            unpack(alignment, row, image, x, y, z);
            if (pbo != 0) GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, pbo);
        }
    }

    private static void unpack(int alignment, int row, int image, int x, int y, int z) {
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, row);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, image);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, x);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, y);
        GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_IMAGES, z);
    }
}
