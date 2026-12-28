package com.replaymod.render.hooks;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.IProgramGL;
import net.lax1dude.eaglercraft.v1_8.internal.IUniformGL;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.FloatBuffer;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.FixedFunctionPipeline;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.IExtPipelineCompiler;
import net.minecraft.client.Minecraft;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_MODELVIEW_MATRIX;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_PROJECTION_MATRIX;

/**
 * Distorts everything which is drawn while it is in use for one of the sides of an omnidirectional stereo image.
 */
public class ODSShader implements IExtPipelineCompiler {
    private static boolean active;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final FloatBuffer matrix = EagRuntime.allocateFloatBuffer(16);
    private final boolean shaders = mc.gameSettings.shaders;
    private final boolean dynamicLights = mc.gameSettings.enableDynamicLights;

    private boolean loaded;
    private boolean leftEye;
    private int direction;

    public static boolean isActive() {
        return active;
    }

    public void setLeftEye(boolean leftEye) {
        this.leftEye = leftEye;
    }

    public void setDirection(int direction) {
        this.direction = direction;
    }

    public void use() {
        if (!loaded) {
            loaded = true;
            if (shaders || dynamicLights) {
                mc.gameSettings.shaders = false;
                mc.gameSettings.enableDynamicLights = false;
                mc.renderGlobal.loadRenderers();
            }
            FixedFunctionPipeline.loadExtensionPipeline(this);
        }
        active = true;
        GlStateManager.enableExtensionPipeline();
    }

    public void stopUsing() {
        GlStateManager.disableExtensionPipeline();
        active = false;
    }

    public void delete() {
        if (loaded) {
            loaded = false;
            FixedFunctionPipeline.loadExtensionPipeline(null);
            if (shaders || dynamicLights) {
                mc.gameSettings.shaders = shaders;
                mc.gameSettings.enableDynamicLights = dynamicLights;
                mc.renderGlobal.loadRenderers();
            }
        }
    }

    @Override
    public String[] getShaderSource(int stateCoreBits, int stateExtBits, Object[] userPointer) {
        String vertex = EagRuntime.getRequiredResourceString("assets/eagler/glsl/core.vsh");
        String distort = EagRuntime.getRequiredResourceString("assets/replaymod/shader/ods.vert");
        int main = vertex.indexOf("void main() {");
        int end = vertex.lastIndexOf("#ifdef _COMPILE_VARYING_POSITION");
        vertex = vertex.substring(0, main) + distort + vertex.substring(main, end)
                + "\tvec4 odsPosition = odsDistort(u_odsModelviewMat4f * vec4(a_position3f, 1.0));\n"
                + "#ifdef _COMPILE_VARYING_POSITION\n\tv_position4f = odsPosition;\n#endif\n"
                + "\tEAGLER_VERT_POSITION = u_odsProjectionMat4f * odsPosition;\n}\n";
        return new String[]{vertex, EagRuntime.getRequiredResourceString("assets/eagler/glsl/core.fsh")};
    }

    @Override
    public int getExtensionStatesCount() {
        return 0;
    }

    @Override
    public int getCurrentExtensionStateBits(int stateCoreBits) {
        return 0;
    }

    @Override
    public int getCoreStateMask(int stateExtBits) {
        return 0xFFFFFFFF;
    }

    @Override
    public void initializeNewShader(IProgramGL compiledProg, int stateCoreBits, int stateExtBits, Object[] userPointer) {
        userPointer[0] = new Uniforms(compiledProg);
    }

    @Override
    public void updatePipeline(IProgramGL compiledProg, int stateCoreBits, int stateExtBits, Object[] userPointer) {
        Uniforms uniforms = (Uniforms) userPointer[0];
        EaglercraftGPU.bindGLShaderProgram(compiledProg);
        matrix.clear();
        GlStateManager.getFloat(GL_MODELVIEW_MATRIX, matrix);
        matrix.flip();
        _wglUniformMatrix4fv(uniforms.modelview, false, matrix);
        matrix.clear();
        GlStateManager.getFloat(GL_PROJECTION_MATRIX, matrix);
        matrix.flip();
        _wglUniformMatrix4fv(uniforms.projection, false, matrix);
        _wglUniform1i(uniforms.leftEye, leftEye ? 1 : 0);
        _wglUniform1i(uniforms.direction, direction);
    }

    @Override
    public void destroyPipeline(IProgramGL shaderProgram, int stateCoreBits, int stateExtBits, Object[] userPointer) {
    }

    private static class Uniforms {
        private final IUniformGL modelview;
        private final IUniformGL projection;
        private final IUniformGL leftEye;
        private final IUniformGL direction;

        private Uniforms(IProgramGL program) {
            modelview = _wglGetUniformLocation(program, "u_odsModelviewMat4f");
            projection = _wglGetUniformLocation(program, "u_odsProjectionMat4f");
            leftEye = _wglGetUniformLocation(program, "leftEye");
            direction = _wglGetUniformLocation(program, "direction");
        }
    }
}
