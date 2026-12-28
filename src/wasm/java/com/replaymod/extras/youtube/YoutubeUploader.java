package com.replaymod.extras.youtube;

import com.google.common.util.concurrent.ListenableFuture;
import com.replaymod.render.RenderSettings;

public class YoutubeUploader {
    public static boolean isSupported() {
        return false;
    }

    public YoutubeUploader(String clientId, byte[] video, int videoFrames, String thumbnailFormat, byte[] thumbnailImage,
                           RenderSettings settings, VideoVisibility videoVisibility, String title, String description, String[] tags) {
        throw new UnsupportedOperationException();
    }

    public ListenableFuture<String> upload() {
        throw new UnsupportedOperationException();
    }

    public void cancel() {
    }

    public boolean isCancelled() {
        return false;
    }

    public UploadState getState() {
        return null;
    }

    public double getProgress() {
        return 0;
    }
}
