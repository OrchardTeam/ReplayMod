package com.replaymod.render.utils;

import java.nio.ByteBuffer;

public class ByteBufferPool {
    private static ByteBuffer last;

    public static ByteBuffer allocate(int size) {
        ByteBuffer buffer = last;
        last = null;
        return buffer != null && buffer.capacity() == size ? buffer : ByteBuffer.wrap(new byte[size]);
    }

    public static void release(ByteBuffer buffer) {
        buffer.clear();
        last = buffer;
    }
}
