package com.replaymod.extras.youtube;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.replaymod.core.ReplayMod;
import com.replaymod.render.RenderSettings;
import com.replaymod.render.VideoWriter;
import com.replaymod.render.metadata.MetadataInjector;
import ffmpeg.single.FFmpeg;
import ffmpeg.single.FFmpegProcess;
import org.json.JSONArray;
import org.json.JSONObject;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

import java.io.IOException;

public class YoutubeUploader {
    private final String clientId;
    private final byte[] video;
    private final int videoFrames;
    private final String thumbnailFormat;
    private final byte[] thumbnailImage;
    private final RenderSettings settings;
    private final VideoVisibility videoVisibility;
    private final String title;
    private final String description;
    private final String[] tags;

    private FFmpegProcess process;
    private JSObject request;
    private UploadState state;
    private boolean cancelled;

    public static boolean isSupported() {
        return true;
    }

    public YoutubeUploader(String clientId, byte[] video, int videoFrames, String thumbnailFormat, byte[] thumbnailImage,
                           RenderSettings settings, VideoVisibility videoVisibility, String title, String description, String[] tags) {
        this.clientId = clientId;
        this.video = video;
        this.videoFrames = videoFrames;
        this.thumbnailFormat = thumbnailFormat;
        this.thumbnailImage = thumbnailImage;
        this.settings = settings;
        this.videoVisibility = videoVisibility;
        this.title = title;
        this.description = description;
        this.tags = tags;
    }

    public ListenableFuture<String> upload() {
        SettableFuture<String> future = SettableFuture.create();
        new Thread(() -> {
            try {
                state = UploadState.AUTH;
                String token = auth();

                state = UploadState.PREPARE_VIDEO;
                byte[] processed = preUpload();

                state = UploadState.UPLOAD;
                String id = doUpload(token, processed);
                if (thumbnailImage != null) {
                    doThumbUpload(token, id);
                }

                state = UploadState.CLEANUP;
                ReplayMod.instance.runLater(() -> future.set(id));
            } catch (Throwable t) {
                ReplayMod.instance.runLater(() -> future.setException(t));
            }
        }).start();
        return future;
    }

    public void cancel() {
        cancelled = true;
        if (process != null) {
            process.destroy();
        }
        if (request != null) {
            abort(request);
        }
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public UploadState getState() {
        return state;
    }

    public double getProgress() {
        if (state == UploadState.PREPARE_VIDEO && process != null) {
            String log = process.log();
            int start = log.lastIndexOf("frame=");
            if (start >= 0) {
                String frame = log.substring(start + 6).trim();
                int end = frame.indexOf(' ');
                try {
                    return Math.min(1, Integer.parseInt(end < 0 ? frame : frame.substring(0, end)) / (double) videoFrames);
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
            return 0;
        }
        return state == UploadState.UPLOAD && request != null ? progress(request) : 0;
    }

    private String auth() throws IOException {
        if (!hosted()) {
            throw new IOException("Google only allows signing in from a hosted page, not from an opened file");
        }
        return await(signIn(clientId));
    }

    private byte[] preUpload() throws IOException {
        if (settings.getRenderMethod() == RenderSettings.RenderMethod.ODS) {
            VideoWriter.load();
            process = FFmpeg.process("-i", "input.mp4", "-vf", "scale=iw:iw*9/16,setdar=16:9", "-c:v", "libx264",
                    "-preset", "slow", "-crf", "16", "output.mp4").input("input.mp4", video).start();
            int code = process.waitFor();
            if (cancelled) {
                throw new IOException("Cancelled");
            }
            if (code != 0) {
                throw new IOException("FFmpeg returned: " + code);
            }
            return MetadataInjector.injectODSMetadata(process.file("output.mp4"));
        } else if (settings.getRenderMethod() == RenderSettings.RenderMethod.EQUIRECTANGULAR && !settings.isInject360Metadata()) {
            return MetadataInjector.inject360Metadata(video);
        }
        return video;
    }

    private String doUpload(String token, byte[] processed) throws IOException {
        JSONArray videoTags = new JSONArray();
        for (String tag : tags) {
            if (!tag.trim().isEmpty()) {
                videoTags.put(tag.trim());
            }
        }
        JSONObject body = new JSONObject();
        body.put("snippet", new JSONObject().put("title", title).put("description", description).put("tags", videoTags));
        body.put("status", new JSONObject().put("privacyStatus", videoVisibility.name().toLowerCase()));

        String location = await(startUpload(token, body.toString(), processed.length));
        return new JSONObject(await(send("PUT", location, token, "video/*", processed))).getString("id");
    }

    private void doThumbUpload(String token, String id) {
        try {
            await(send("POST", "https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=" + id, token,
                    "image/" + thumbnailFormat, thumbnailImage));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String await(JSObject request) throws IOException {
        this.request = request;
        while (!done(request)) {
            if (cancelled) {
                throw new IOException("Cancelled");
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
        String error = error(request);
        if (error != null) {
            throw new IOException(error);
        }
        return result(request);
    }

    @JSBody(script = "return location.protocol === 'https:' || location.protocol === 'http:';")
    private static native boolean hosted();

    @JSBody(params = "clientId", script = "var request = { done: false };"
            + "function fail(message) { request.error = message; request.done = true; }"
            + "function open() {"
            + "  window.google.accounts.oauth2.initTokenClient({"
            + "    client_id: clientId,"
            + "    scope: 'https://www.googleapis.com/auth/youtube.upload',"
            + "    callback: function(answer) {"
            + "      if (answer.access_token) { request.result = answer.access_token; request.done = true; }"
            + "      else { fail(answer.error_description || answer.error || 'Google refused the sign in'); }"
            + "    },"
            + "    error_callback: function(error) { fail(error.message || error.type); }"
            + "  }).requestAccessToken();"
            + "}"
            + "if (window.google && window.google.accounts) { open(); } else {"
            + "  var element = document.createElement('script');"
            + "  element.src = 'https://accounts.google.com/gsi/client';"
            + "  element.onload = open;"
            + "  element.onerror = function() { fail('Could not load the Google sign in'); };"
            + "  document.head.appendChild(element);"
            + "}"
            + "return request;")
    private static native JSObject signIn(String clientId);

    @JSBody(params = {"token", "body", "size"}, script = "var request = { done: false };"
            + "var http = request.http = new XMLHttpRequest();"
            + "http.open('POST', 'https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status');"
            + "http.setRequestHeader('Authorization', 'Bearer ' + token);"
            + "http.setRequestHeader('Content-Type', 'application/json; charset=UTF-8');"
            + "http.setRequestHeader('X-Upload-Content-Length', String(size));"
            + "http.setRequestHeader('X-Upload-Content-Type', 'video/*');"
            + "http.onload = function() {"
            + "  if (http.status === 200) { request.result = http.getResponseHeader('Location'); }"
            + "  else { request.error = 'YouTube answered ' + http.status + ' ' + http.responseText; }"
            + "  request.done = true;"
            + "};"
            + "http.onerror = function() { request.error = 'Could not reach YouTube'; request.done = true; };"
            + "http.send(body);"
            + "return request;")
    private static native JSObject startUpload(String token, String body, int size);

    @JSBody(params = {"method", "address", "token", "type", "data"}, script = "var request = { done: false, progress: 0 };"
            + "var http = request.http = new XMLHttpRequest();"
            + "http.open(method, address);"
            + "http.setRequestHeader('Authorization', 'Bearer ' + token);"
            + "http.setRequestHeader('Content-Type', type);"
            + "http.upload.onprogress = function(event) { request.progress = event.loaded / event.total; };"
            + "http.onload = function() {"
            + "  if (http.status === 200 || http.status === 201) { request.result = http.responseText; }"
            + "  else { request.error = 'YouTube answered ' + http.status + ' ' + http.responseText; }"
            + "  request.done = true;"
            + "};"
            + "http.onerror = function() { request.error = 'The connection to YouTube was lost'; request.done = true; };"
            + "http.send(data);"
            + "return request;")
    private static native JSObject send(String method, String address, String token, String type, byte[] data);

    @JSBody(params = "request", script = "return request.done;")
    private static native boolean done(JSObject request);

    @JSBody(params = "request", script = "return request.error || null;")
    private static native String error(JSObject request);

    @JSBody(params = "request", script = "return request.result || null;")
    private static native String result(JSObject request);

    @JSBody(params = "request", script = "return request.progress || 0;")
    private static native double progress(JSObject request);

    @JSBody(params = "request", script = "if (request.http) { request.http.abort(); }")
    private static native void abort(JSObject request);
}
