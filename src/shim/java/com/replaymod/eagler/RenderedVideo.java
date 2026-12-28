package com.replaymod.eagler;

public class RenderedVideo {
    private static String name;
    private static byte[] data;

    private RenderedVideo() {
    }

    public static void set(String videoName, byte[] videoData) {
        name = videoName;
        data = videoData;
    }

    public static byte[] get(String videoName) {
        return videoName.equals(name) ? data : null;
    }

    public static void clear() {
        name = null;
        data = null;
    }
}
