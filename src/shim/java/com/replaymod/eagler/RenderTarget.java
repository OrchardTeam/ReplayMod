package com.replaymod.eagler;

import com.replaymod.render.utils.ByteBufferPool;
import net.lax1dude.eaglercraft.v1_8.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.v1_8.internal.IRenderbufferGL;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.ext.deferred.ExtGLEnums.*;

public class RenderTarget {
    private IFramebufferGL framebuffer;
    private IRenderbufferGL depth;
    private int texture = -1;
    private int width;
    private int height;
    private ByteBuffer pixels;

    public static void bindDisplay(int width, int height) {
        _wglBindFramebuffer(_GL_FRAMEBUFFER, null);
        GlStateManager.viewport(0, 0, width, height);
    }

    public void bind(int width, int height) {
        if (this.width != width || this.height != height) {
            delete();
            create(width, height);
        }
        _wglBindFramebuffer(_GL_FRAMEBUFFER, framebuffer);
        GlStateManager.viewport(0, 0, width, height);
    }

    private void create(int width, int height) {
        this.width = width;
        this.height = height;
        framebuffer = _wglCreateFramebuffer();
        depth = _wglCreateRenderbuffer();
        texture = GlStateManager.generateTexture();
        _wglBindFramebuffer(_GL_FRAMEBUFFER, framebuffer);
        GlStateManager.bindTexture(texture);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        _wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        _wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(texture), 0);
        _wglBindRenderbuffer(_GL_RENDERBUFFER, depth);
        _wglRenderbufferStorage(_GL_RENDERBUFFER, _GL_DEPTH_COMPONENT32F, width, height);
        _wglFramebufferRenderbuffer(_GL_FRAMEBUFFER, _GL_DEPTH_ATTACHMENT, _GL_RENDERBUFFER, depth);
        pixels = PlatformRuntime.allocateByteBuffer(width * height * 4);
    }

    public java.nio.ByteBuffer read() {
        _wglBindFramebuffer(_GL_FRAMEBUFFER, framebuffer);
        pixels.clear();
        _wglReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        java.nio.ByteBuffer frame = ByteBufferPool.allocate(width * height * 3);
        byte[] bytes = frame.array();
        for (int i = 0, j = 0, l = width * height; i < l; i++) {
            int color = pixels.getInt(i * 4);
            bytes[j++] = (byte) color;
            bytes[j++] = (byte) (color >> 8);
            bytes[j++] = (byte) (color >> 16);
        }
        return frame;
    }

    public void unbind(int width, int height) {
        bindDisplay(width, height);
    }

    public void delete() {
        if (framebuffer != null) {
            _wglDeleteFramebuffer(framebuffer);
            _wglDeleteRenderbuffer(depth);
            GlStateManager.deleteTexture(texture);
            PlatformRuntime.freeByteBuffer(pixels);
            framebuffer = null;
            width = height = 0;
        }
    }
}
