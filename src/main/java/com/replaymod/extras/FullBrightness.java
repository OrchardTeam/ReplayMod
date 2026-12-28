package com.replaymod.extras;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import com.replaymod.core.ReplayMod;
import com.replaymod.replay.ReplayHandler;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.events.ReplayOpenEvent;
import com.replaymod.replay.gui.overlay.GuiReplayOverlay;
import de.johni0702.minecraft.gui.element.GuiImage;
import de.johni0702.minecraft.gui.element.IGuiImage;
import de.johni0702.minecraft.gui.layout.HorizontalLayout;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.lax1dude.eaglercraft.v1_8.Keyboard;
import net.lax1dude.eaglercraft.v1_8.internal.KeyboardConstants;

public class FullBrightness implements Extra, EventListener {
    private ReplayModReplay module;

    private final IGuiImage indicator = new GuiImage().setTexture(ReplayMod.TEXTURE, 90, 20, 19, 13).setSize(19, 13);

    private GameSettings gameSettings;
    private boolean active;
    private float originalGamma;

    @Override
    public void register(final ReplayMod mod) throws Exception {
        this.module = ReplayModReplay.instance;
        this.gameSettings = mod.getMinecraft().gameSettings;

        mod.getKeyBindingRegistry().registerKeyBinding("replaymod.input.lighting", KeyboardConstants.KEY_Z, new Runnable() {
            @Override
            public void run() {
                active = !active;
                mod.getMinecraft().entityRenderer.lightmapUpdateNeeded = true;
                ReplayHandler replayHandler = module.getReplayHandler();
                if (replayHandler != null) {
                    updateIndicator(replayHandler.getOverlay());
                }
            }
        });

        FMLCommonHandler.instance().bus().register(this);
    }

    public void preRender(TickEvent.RenderTickEvent event) {
        if (active && module.getReplayHandler() != null) {
            if (event.phase == TickEvent.Phase.START) {
                originalGamma = gameSettings.gammaSetting;
                gameSettings.gammaSetting = 1000;
            } else if (event.phase == TickEvent.Phase.END) {
                gameSettings.gammaSetting = originalGamma;
            }
        }
    }

    public void replayOpened(ReplayOpenEvent.Post event) {
        updateIndicator(event.getReplayHandler().getOverlay());
    }

    private void updateIndicator(GuiReplayOverlay overlay) {
        if (active) {
            overlay.statusIndicatorPanel.addElements(new HorizontalLayout.Data(1), indicator);
        } else {
            overlay.statusIndicatorPanel.removeElement(indicator);
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof TickEvent.RenderTickEvent && priority == EventPriority.NORMAL) {
            preRender((TickEvent.RenderTickEvent) event);
        }
        if (event instanceof ReplayOpenEvent.Post && priority == EventPriority.NORMAL) {
            replayOpened((ReplayOpenEvent.Post) event);
        }
    }
}
