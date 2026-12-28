package com.replaymod.eagler;

import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums;

public class GL11 {
    public static void glPushAttrib(int mask) {
    }

    public static void glPopAttrib() {
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.color(1, 1, 1, 1);
        EaglercraftGPU.glLineWidth(1);
    }

    public static void glEnable(int cap) {
        set(cap, true);
    }

    public static void glDisable(int cap) {
        set(cap, false);
    }

    private static void set(int cap, boolean on) {
        switch (cap) {
            case RealOpenGLEnums.GL_LIGHTING:
                if (on) GlStateManager.enableLighting();
                else GlStateManager.disableLighting();
                break;
            case RealOpenGLEnums.GL_TEXTURE_2D:
                if (on) GlStateManager.enableTexture2D();
                else GlStateManager.disableTexture2D();
                break;
            case RealOpenGLEnums.GL_BLEND:
                if (on) GlStateManager.enableBlend();
                else GlStateManager.disableBlend();
                break;
            case RealOpenGLEnums.GL_DEPTH_TEST:
                if (on) GlStateManager.enableDepth();
                else GlStateManager.disableDepth();
                break;
            default:
                throw new IllegalArgumentException("Unknown capability " + cap);
        }
    }

    public static void glBlendFunc(int source, int target) {
        GlStateManager.blendFunc(source, target);
    }

    public static void glLineWidth(float width) {
        EaglercraftGPU.glLineWidth(width);
    }

    public static void glPushMatrix() {
        GlStateManager.pushMatrix();
    }

    public static void glPopMatrix() {
        GlStateManager.popMatrix();
    }

    public static void glTranslated(double x, double y, double z) {
        GlStateManager.translate((float) x, (float) y, (float) z);
    }

    public static void glNormal3f(float x, float y, float z) {
        EaglercraftGPU.glNormal3f(x, y, z);
    }

    public static void glRotatef(float angle, float x, float y, float z) {
        GlStateManager.rotate(angle, x, y, z);
    }

    public static void glRotated(double angle, double x, double y, double z) {
        GlStateManager.rotate((float) angle, (float) x, (float) y, (float) z);
    }
}
