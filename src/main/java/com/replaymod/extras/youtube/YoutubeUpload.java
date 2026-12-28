package com.replaymod.extras.youtube;

import com.replaymod.core.ReplayMod;
import com.replaymod.core.SettingsRegistry;
import com.replaymod.eagler.RenderedVideo;
import com.replaymod.extras.Extra;
import com.replaymod.render.gui.GuiRenderingDone;
import de.johni0702.minecraft.gui.container.GuiScreen;
import de.johni0702.minecraft.gui.element.GuiButton;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.EventPriority;

public class YoutubeUpload implements Extra, EventListener {
    public static final SettingsRegistry.SettingKey<String> CLIENT_ID =
            new SettingsRegistry.SettingKeys<>("youtube", "clientId", null, "");

    @Override
    public void register(ReplayMod mod) {
        mod.getSettingsRegistry().register(CLIENT_ID);
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void onGuiOpen(GuiScreenEvent.InitGuiEvent.Post event) {
        if (GuiScreen.from(event.gui) instanceof GuiRenderingDone) {
            GuiRenderingDone gui = (GuiRenderingDone) GuiScreen.from(event.gui);
            // Check if there already is a youtube button
            if (!YoutubeUploader.isSupported() || RenderedVideo.get(gui.videoFile.getName()) == null
                    || gui.actionsPanel.getChildren().stream().anyMatch(it -> it instanceof YoutubeButton)) {
                return; // Button already added
            }
            // Add the Upload to YouTube button to actions panel
            gui.actionsPanel.addElements(null,
                    new YoutubeButton().onClick(() ->
                            new GuiYoutubeUpload(gui, gui.videoFile, gui.videoFrames, gui.settings).display()
                    ).setSize(200, 20).setI18nLabel("replaymod.gui.youtubeupload"));
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof GuiScreenEvent.InitGuiEvent.Post && priority == EventPriority.NORMAL) {
            onGuiOpen((GuiScreenEvent.InitGuiEvent.Post) event);
        }
    }

    private static class YoutubeButton extends GuiButton {}
}
