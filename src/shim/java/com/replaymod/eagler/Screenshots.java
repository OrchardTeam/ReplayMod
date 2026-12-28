package com.replaymod.eagler;

import net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums;

public class Screenshots {
    public static ImageData read(int sourceWidth, int sourceHeight, int width, int height) {
        ByteBuffer buffer = PlatformRuntime.allocateByteBuffer(sourceWidth * sourceHeight * 4);
        int[] source = new int[sourceWidth * sourceHeight];
        try {
            PlatformOpenGL._wglReadPixels(0, 0, sourceWidth, sourceHeight, RealOpenGLEnums.GL_RGBA, RealOpenGLEnums.GL_UNSIGNED_BYTE, buffer);
            for (int i = 0; i < source.length; i++) {
                source[i] = buffer.getInt(i * 4);
            }
        } finally {
            PlatformRuntime.freeByteBuffer(buffer);
        }
        float scale = Math.min((float) sourceWidth / width, (float) sourceHeight / height);
        float left = (sourceWidth - width * scale) / 2;
        float top = (sourceHeight - height * scale) / 2;
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            int row = sourceHeight - 1 - Math.min(sourceHeight - 1, (int) (top + (y + 0.5f) * scale));
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = source[row * sourceWidth + Math.min(sourceWidth - 1, (int) (left + (x + 0.5f) * scale))] | 0xFF000000;
            }
        }
        return new ImageData(width, height, pixels, true);
    }
}
