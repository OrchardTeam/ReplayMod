package com.replaymod.editor;

import com.replaymod.core.ReplayMod;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;

public class ReplayModEditor {
    public static final String MOD_ID = "replaymod-editor";

    public static ReplayModEditor instance = new ReplayModEditor();

    private ReplayMod core;

    public static Logger LOGGER;

    public void preInit() {
        ReplayModEditor.LOGGER = LogManager.getLogger(MOD_ID);
        core = ReplayMod.instance;

    }

    public ReplayMod getCore() {
        return core;
    }
}
