package com.replaymod.replaystudio.io;

import com.replaymod.replaystudio.PacketData;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class ReplayOutputStream extends DataOutputStream {
    public ReplayOutputStream(OutputStream out) {
        super(out);
    }

    public void write(PacketData packet) throws IOException {
        writeInt((int) packet.getTime());
        writeInt(packet.getBytes().length);
        write(packet.getBytes());
    }
}
