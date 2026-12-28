package com.replaymod.render;

import org.teavm.jso.JSBody;
import com.replaymod.render.frame.RGBFrame;
import com.replaymod.render.rendering.FrameConsumer;
import com.replaymod.render.rendering.VideoRenderer;
import com.replaymod.render.utils.ByteBufferPool;
import ffmpeg.single.FFmpeg;
import ffmpeg.single.FFmpegProcess;
import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import org.lwjgl.util.ReadableDimension;

import com.replaymod.eagler.File;
import com.replaymod.eagler.RenderedVideo;
import com.replaymod.render.metadata.MetadataInjector;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.replaymod.render.ReplayModRender.LOGGER;
import static org.apache.commons.lang3.Validate.isTrue;

public class VideoWriter implements FrameConsumer<RGBFrame> {

    private final VideoRenderer renderer;
    private final RenderSettings settings;
    private final FFmpegProcess process;
    private final String commandArgs;
    private volatile boolean aborted;
    private boolean closed;

    public VideoWriter(final VideoRenderer renderer) throws IOException {
        this.renderer = renderer;
        this.settings = renderer.getRenderSettings();

        String fileName = settings.getOutputFile().getName();

        commandArgs = settings.getExportArguments()
                    .replace("%WIDTH%", String.valueOf(settings.getVideoWidth()))
                    .replace("%HEIGHT%", String.valueOf(settings.getVideoHeight()))
                    .replace("%FPS%", String.valueOf(settings.getFramesPerSecond()))
                    .replace("%FILENAME%", fileName)
                    .replace("%BITRATE%", String.valueOf(settings.getBitRate()))
                    .replace("%FILTERS%", settings.getVideoFilters());

        LOGGER.info("Starting FFmpeg with args: {}", commandArgs);
        try {
            RenderedVideo.clear();
            load();
            process = FFmpeg.process(split(commandArgs)).start();
        } catch (IOException e) {
            throw new FFmpegExceptions.NoFFmpegException(e);
        }
    }

    public static void load() throws IOException {
        FFmpeg.load(location());
    }

    @JSBody(script = "var element = window.ffmpegSingle;"
            + "return element ? URL.createObjectURL(new Blob([element.textContent], { type: 'text/javascript' })) : 'ffmpeg-single.js';")
    private static native String location();

    private static String[] split(String line) {
        List<String> args = new ArrayList<>();
        StringBuilder arg = new StringBuilder();
        char quote = 0;
        boolean started = false;
        for (char c : line.toCharArray()) {
            if (quote != 0 && c == quote) {
                quote = 0;
            } else if (quote == 0 && (c == '"' || c == '\'')) {
                quote = c;
                started = true;
            } else if (quote == 0 && c == ' ') {
                if (started) {
                    args.add(arg.toString());
                    arg.setLength(0);
                    started = false;
                }
            } else {
                arg.append(c);
                started = true;
            }
        }
        if (started) {
            args.add(arg.toString());
        }
        return args.toArray(new String[0]);
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        if (aborted) {
            process.destroy();
            return;
        }
        if (process.waitFor() != 0) {
            renderer.setFailure(new FFmpegExceptions.FFmpegStartupException(settings, process.log()));
            return;
        }
        for (String name : process.files()) {
            byte[] video = process.file(name);
            if (settings.isInject360Metadata()) {
                video = settings.getRenderMethod() == RenderSettings.RenderMethod.ODS
                        ? MetadataInjector.injectODSMetadata(video) : MetadataInjector.inject360Metadata(video);
            }
            if (name.equals(settings.getOutputFile().getName())) {
                RenderedVideo.set(name, video);
            }
            EagRuntime.downloadFileWithName(name, video);
        }
    }

    @Override
    public void consume(RGBFrame frame) {
        try {
            checkSize(frame.getSize());
            byte[] data = new byte[frame.getByteBuffer().remaining()];
            frame.getByteBuffer().get(data);
            process.write(data);
            ByteBufferPool.release(frame.getByteBuffer());
        } catch (Throwable t) {
            if (aborted) {
                return;
            }
            try {
                // Check whether this is a failure right at the beginning of the rendering process
                // or at some later point (ffmpeg won't print the output file until the first frame
                // has been written to stdin, so we can't already check for invalid args in <init>).
                getVideoFile();
            } catch (FFmpegExceptions.FFmpegStartupException e) {
                // Possibly invalid ffmpeg arguments
                renderer.setFailure(e);
                return;
            }
            CrashReport report = CrashReport.makeCrashReport(t, "Exporting frame");
            CrashReportCategory exportDetails = report.makeCategory("Export details");
            exportDetails.addCrashSection("Export command", settings.getExportCommand());
            exportDetails.addCrashSection("Export args", commandArgs);
            Minecraft.getMinecraft().crashed(report);
        }
    }

    private void checkSize(ReadableDimension size) {
        checkSize(size.getWidth(), size.getHeight());
    }

    private void checkSize(int width, int height) {
        isTrue(width == settings.getVideoWidth(), "Width has to be %d but was %d", settings.getVideoWidth(), width);
        isTrue(height == settings.getVideoHeight(), "Height has to be %d but was %d", settings.getVideoHeight(), height);
    }

    public void abort() {
        aborted = true;
        process.destroy();
    }

    public File getVideoFile() throws FFmpegExceptions.FFmpegStartupException {
        String log = process.log();
        for (String line : log.split("\n")) {
            if (line.startsWith("Output #0")) {
                String fileName = line.substring(line.indexOf(", to '") + 6, line.lastIndexOf('\''));
                return new File(settings.getOutputFile().getParentFile(), fileName);
            }
        }
        throw new FFmpegExceptions.FFmpegStartupException(settings, log);
    }
}
