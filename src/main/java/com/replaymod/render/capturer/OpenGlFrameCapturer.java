package com.replaymod.render.capturer;

import com.replaymod.render.frame.OpenGlFrame;
import com.replaymod.render.rendering.Frame;
import com.replaymod.render.rendering.FrameCapturer;
import com.replaymod.eagler.RenderTarget;
import net.minecraft.client.Minecraft;
import org.lwjgl.util.Dimension;
import org.lwjgl.util.ReadableDimension;
import org.lwjgl.util.WritableDimension;

import java.io.IOException;

import static net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_COLOR_BUFFER_BIT;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_DEPTH_BUFFER_BIT;

public abstract class OpenGlFrameCapturer<F extends Frame, D extends CaptureData> implements FrameCapturer<F> {
    protected final WorldRenderer worldRenderer;
    protected final RenderInfo renderInfo;
    protected int framesDone;
    private RenderTarget frameBuffer;

    private final Minecraft mc = Minecraft.getMinecraft();

    public OpenGlFrameCapturer(WorldRenderer worldRenderer, RenderInfo renderInfo) {
        this.worldRenderer = worldRenderer;
        this.renderInfo = renderInfo;
    }

    protected final ReadableDimension frameSize = new ReadableDimension() {
        @Override
        public int getWidth() {
            return getFrameWidth();
        }

        @Override
        public int getHeight() {
            return getFrameHeight();
        }

        @Override
        public void getSize(WritableDimension dest) {
            dest.setSize(getWidth(), getHeight());
        }
    };

    protected int getFrameWidth() {
        return renderInfo.getFrameSize().getWidth();
    }

    protected int getFrameHeight() {
        return renderInfo.getFrameSize().getHeight();
    }

    @Override
    public boolean isDone() {
        return framesDone >= renderInfo.getTotalFrames();
    }

    protected OpenGlFrame renderFrame(int frameId, float partialTicks) {
        return renderFrame(frameId, partialTicks, null);
    }

    protected OpenGlFrame renderFrame(int frameId, float partialTicks, D captureData) {
        int displayWidth = mc.displayWidth;
        int displayHeight = mc.displayHeight;
        mc.displayWidth = getFrameWidth();
        mc.displayHeight = getFrameHeight();
        if (frameBuffer == null) {
            frameBuffer = new RenderTarget();
        }
        frameBuffer.bind(getFrameWidth(), getFrameHeight());
        pushMatrix();
        clearColor(0, 0, 0, 1);
        clear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        enableTexture2D();
        try {
            worldRenderer.renderWorld(partialTicks, captureData);
            return new OpenGlFrame(frameId, new Dimension(getFrameWidth(), getFrameHeight()), frameBuffer.read());
        } finally {
            popMatrix();
            mc.displayWidth = displayWidth;
            mc.displayHeight = displayHeight;
            frameBuffer.unbind(displayWidth, displayHeight);
        }
    }

    @Override
    public void close() throws IOException {
        worldRenderer.close();
        if (frameBuffer != null) {
            frameBuffer.delete();
        }
    }
}
