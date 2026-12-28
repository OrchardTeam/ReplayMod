package com.replaymod.render.rendering;

import net.minecraft.crash.CrashReport;
import net.minecraft.util.ReportedException;


public class Pipeline<R extends Frame, P extends Frame> implements Runnable {

    private final FrameCapturer<R> capturer;
    private final FrameProcessor<R, P> processor;
    private final FrameConsumer<P> consumer;

    private boolean cancelled;

    public Pipeline(FrameCapturer<R> capturer, FrameProcessor<R, P> processor, FrameConsumer<P> consumer) {
        this.capturer = capturer;
        this.processor = processor;
        this.consumer = consumer;
    }

    @Override
    public void run() {
        while (!capturer.isDone() && !cancelled) {
            R rawFrame = capturer.process();
            if (rawFrame != null && !cancelled) {
                consumer.consume(processor.process(rawFrame));
            }
        }

        try {
            capturer.close();
            processor.close();
            consumer.close();
        } catch (Throwable t) {
            CrashReport crashReport = CrashReport.makeCrashReport(t, "Cleaning up rendering pipeline");
            throw new ReportedException(crashReport);
        }
    }

    public void cancel() {
        cancelled = true;
    }
}
