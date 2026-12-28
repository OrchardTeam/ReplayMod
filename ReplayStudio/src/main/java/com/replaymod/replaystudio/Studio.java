package com.replaymod.replaystudio;

public interface Studio {
    String getVersion();

    boolean isCompatible(int fileVersion);
}
