package com.replaymod.render;

import com.replaymod.eagler.File;
import com.replaymod.render.frame.RGBFrame;
import com.replaymod.render.rendering.FrameConsumer;
import com.replaymod.render.rendering.VideoRenderer;

import java.io.IOException;

public class VideoWriter implements FrameConsumer<RGBFrame> {
    public VideoWriter(VideoRenderer renderer) throws IOException {
        throw new FFmpegExceptions.NoFFmpegException(new IOException("Exporting needs the JavaScript build"));
    }

    @Override
    public void consume(RGBFrame frame) {
    }

    @Override
    public void close() throws IOException {
    }

    public void abort() {
    }

    public File getVideoFile() throws FFmpegExceptions.FFmpegStartupException {
        throw new UnsupportedOperationException();
    }
}
