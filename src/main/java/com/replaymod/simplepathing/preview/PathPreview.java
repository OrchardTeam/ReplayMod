package com.replaymod.simplepathing.preview;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import com.replaymod.core.ReplayMod;
import com.replaymod.core.SettingsRegistry;
import com.replaymod.core.events.SettingsChangedEvent;
import com.replaymod.replay.ReplayHandler;
import com.replaymod.replay.events.ReplayCloseEvent;
import com.replaymod.replay.events.ReplayOpenEvent;
import com.replaymod.simplepathing.ReplayModSimplePathing;
import com.replaymod.simplepathing.Setting;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.lax1dude.eaglercraft.v1_8.Keyboard;
import net.lax1dude.eaglercraft.v1_8.internal.KeyboardConstants;

public class PathPreview implements EventListener {
    private final ReplayModSimplePathing mod;

    private ReplayHandler replayHandler;
    private PathPreviewRenderer renderer;

    public PathPreview(ReplayModSimplePathing mod) {
        this.mod = mod;
    }

    public void register() {
        FMLCommonHandler.instance().bus().register(this);

        ReplayMod core = mod.getCore();
        mod.getCore().getKeyBindingRegistry().registerKeyBinding("replaymod.input.pathpreview", KeyboardConstants.KEY_H, () -> {
            SettingsRegistry registry = core.getSettingsRegistry();
            registry.set(Setting.PATH_PREVIEW, !registry.get(Setting.PATH_PREVIEW));
            registry.save();
        });
    }

    public void onReplayOpen(ReplayOpenEvent.Post event) {
        replayHandler = event.getReplayHandler();
        update();
    }

    public void onReplayClose(ReplayCloseEvent.Pre event) {
        replayHandler = null;
        update();
    }

    public void onSettingsChanged(SettingsChangedEvent event) {
        if (event.getKey() == Setting.PATH_PREVIEW) {
            update();
        }
    }

    private void update() {
        if (mod.getCore().getSettingsRegistry().get(Setting.PATH_PREVIEW) && replayHandler != null) {
            if (renderer == null) {
                renderer = new PathPreviewRenderer(mod, replayHandler);
                renderer.register();
            }
        } else {
            if (renderer != null) {
                renderer.unregister();
                renderer = null;
            }
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof ReplayOpenEvent.Post && priority == EventPriority.NORMAL) {
            onReplayOpen((ReplayOpenEvent.Post) event);
        }
        if (event instanceof ReplayCloseEvent.Pre && priority == EventPriority.NORMAL) {
            onReplayClose((ReplayCloseEvent.Pre) event);
        }
        if (event instanceof SettingsChangedEvent && priority == EventPriority.NORMAL) {
            onSettingsChanged((SettingsChangedEvent) event);
        }
    }
}
