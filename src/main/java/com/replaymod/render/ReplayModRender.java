package com.replaymod.render;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import com.replaymod.core.ReplayMod;
import com.replaymod.render.utils.RenderJob;
import com.replaymod.replay.events.ReplayCloseEvent;
import net.minecraft.crash.CrashReport;
import net.minecraft.util.ReportedException;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;

import com.replaymod.eagler.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ReplayModRender implements EventListener {
    public static final String MOD_ID = "replaymod-render";

    public static ReplayModRender instance = new ReplayModRender();

    private ReplayMod core;

    public static Logger LOGGER;

    private Configuration configuration;
    private final List<RenderJob> renderQueue = new ArrayList<>();

    public ReplayMod getCore() {
        return core;
    }

    public void preInit() {
        LOGGER = LogManager.getLogger(MOD_ID);
        core = ReplayMod.instance;
        configuration = new Configuration("replaymod-render");
        configuration.load();

        FMLCommonHandler.instance().bus().register(this);

        core.getSettingsRegistry().register(Setting.ALL);
    }

    public void onReplayClose(ReplayCloseEvent.Post event) {
        renderQueue.clear();
    }

    public File getVideoFolder() {
        String path = core.getSettingsRegistry().get(Setting.RENDER_PATH);
        return new File(path.startsWith("./") ? path.substring(2) : path);
    }

    public Configuration getConfiguration() {
        return configuration;
    }

    public List<RenderJob> getRenderQueue() {
        return renderQueue;
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof ReplayCloseEvent.Post && priority == EventPriority.NORMAL) {
            onReplayClose((ReplayCloseEvent.Post) event);
        }
    }
}
