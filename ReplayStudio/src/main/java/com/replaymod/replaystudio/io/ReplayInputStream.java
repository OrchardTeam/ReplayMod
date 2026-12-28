package com.replaymod.replaystudio.io;

import com.replaymod.replaystudio.PacketData;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

public class ReplayInputStream extends DataInputStream {
    public ReplayInputStream(InputStream in) {
        super(in);
    }

    public PacketData readPacket() throws IOException {
        int time = readInt();
        byte[] bytes = new byte[readInt()];
        readFully(bytes);
        return new PacketData(time, bytes);
    }
}
