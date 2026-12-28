package com.replaymod.extras;

import com.replaymod.core.ReplayMod;
import com.replaymod.extras.advancedscreenshots.AdvancedScreenshots;
import com.replaymod.extras.playeroverview.PlayerOverview;
import com.replaymod.extras.youtube.YoutubeUpload;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ReplayModExtras {
    public static final String MOD_ID = "replaymod-extras";

    public static ReplayModExtras instance = new ReplayModExtras();

    private final Map<Class<? extends Extra>, Extra> instances = new HashMap<>();

    public static Logger LOGGER;

    public void preInit() {
        LOGGER = LogManager.getLogger(MOD_ID);
    }

    public void init() {
        for (Extra extra : Arrays.asList(new PlayerOverview(), new FullBrightness(), new HotkeyButtons(), new YoutubeUpload(), new AdvancedScreenshots())) {
            try {
                extra.register(ReplayMod.instance);
                instances.put(extra.getClass(), extra);
            } catch (Throwable t) {
                LOGGER.warn("Failed to load extra " + extra.getClass().getName() + ": ");
                LOGGER.error(t);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends Extra> Optional<T> get(Class<T> cls) {
        return Optional.ofNullable((T) instances.get(cls));
    }
}
