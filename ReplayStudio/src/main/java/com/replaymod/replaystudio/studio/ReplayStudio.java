package com.replaymod.replaystudio.studio;

import com.replaymod.replaystudio.Studio;

public class ReplayStudio implements Studio {
    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public boolean isCompatible(int fileVersion) {
        return fileVersion <= 1;
    }
}
