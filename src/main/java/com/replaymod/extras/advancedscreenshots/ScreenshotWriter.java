package com.replaymod.extras.advancedscreenshots;

import com.replaymod.core.ReplayMod;
import com.replaymod.core.utils.Utils;
import com.replaymod.extras.ReplayModExtras;
import com.replaymod.render.frame.RGBFrame;
import com.replaymod.render.rendering.FrameConsumer;
import com.replaymod.replay.ReplayModReplay;
import net.minecraft.crash.CrashReport;
import org.lwjgl.util.ReadableDimension;

import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import com.replaymod.eagler.File;
import com.replaymod.eagler.Images;
import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class ScreenshotWriter implements FrameConsumer<RGBFrame> {

    private final File outputFile;

    public ScreenshotWriter(File outputFile) {
        this.outputFile = outputFile;
    }

    @Override
    public void consume(RGBFrame frame) {
        // skip the first frame, in which not all chunks are properly loaded
        if (frame.getFrameId() == 0) return;

        try {
            final ReadableDimension frameSize = frame.getSize();

            int[] pixels = new int[frameSize.getWidth() * frameSize.getHeight()];
            for (int i = 0; i < pixels.length; i++) {
                int r = frame.getByteBuffer().get() & 0xff;
                int g = frame.getByteBuffer().get() & 0xff;
                int b = frame.getByteBuffer().get() & 0xff;

                pixels[i] = 0xff << 24 | b << 16 | g << 8 | r;
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Images.write(new ImageData(frameSize.getWidth(), frameSize.getHeight(), pixels, false), out);
            EagRuntime.downloadFileWithName(outputFile.getName(), out.toByteArray());
        } catch (Throwable t) {
            CrashReport report = CrashReport.makeCrashReport(t, "Exporting frame");

            ReplayMod.instance.runLater(() -> Utils.error(ReplayModExtras.LOGGER,
                    ReplayModReplay.instance.getReplayHandler().getOverlay(),
                    report, null));
        }
    }

    @Override
    public void close() throws IOException {

    }
}
