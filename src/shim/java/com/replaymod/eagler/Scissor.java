package com.replaymod.eagler;

import java.util.ArrayList;
import java.util.List;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums;

public class Scissor {
    private static final List<int[]> stack = new ArrayList<>();
    private static int[] current;

    private Scissor() {
    }

    public static void push() {
        stack.add(current);
        PlatformOpenGL._wglEnable(RealOpenGLEnums.GL_SCISSOR_TEST);
    }

    public static void set(int x, int y, int width, int height) {
        current = new int[]{x, y, width, height};
        PlatformOpenGL._wglScissor(x, y, width, height);
    }

    public static void pop() {
        current = stack.remove(stack.size() - 1);
        if (current == null) {
            PlatformOpenGL._wglDisable(RealOpenGLEnums.GL_SCISSOR_TEST);
        } else {
            PlatformOpenGL._wglScissor(current[0], current[1], current[2], current[3]);
        }
    }
}
