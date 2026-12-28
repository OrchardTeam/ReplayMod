package com.replaymod.replaystudio;

import lombok.Data;

@Data
public class PacketData {
    private final long time;
    private final byte[] bytes;
}
