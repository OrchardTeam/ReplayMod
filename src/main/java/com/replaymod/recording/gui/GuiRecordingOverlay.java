package com.replaymod.recording.gui;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import com.replaymod.core.SettingsRegistry;
import com.replaymod.recording.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;

import static com.replaymod.core.ReplayMod.TEXTURE;
import static com.replaymod.core.ReplayMod.TEXTURE_SIZE;

/**
 * Renders overlay during recording.
 */
public class GuiRecordingOverlay implements EventListener {
    private final Minecraft mc;
    private final SettingsRegistry settingsRegistry;
    private final GuiRecordingControls guiControls;

    public GuiRecordingOverlay(Minecraft mc, SettingsRegistry settingsRegistry, GuiRecordingControls guiControls) {
        this.mc = mc;
        this.settingsRegistry = settingsRegistry;
        this.guiControls = guiControls;
    }

    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void unregister() {
        MinecraftForge.EVENT_BUS.unregister(this);
    }

    /**
     * Render the recording icon and text in the top left corner of the screen.
     * @param event Rendered post game overlay
     */
    public void renderRecordingIndicator(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        if (guiControls.isStopped()) return;
        if (settingsRegistry.get(Setting.INDICATOR)) {
            FontRenderer fontRenderer = mc.fontRendererObj;
            fontRenderer.drawString(I18n.format(guiControls.isPaused() ? "replaymod.gui.paused" : "replaymod.gui.recording").toUpperCase(), 30, 34 - (fontRenderer.FONT_HEIGHT / 2), 0xffffffff);
            mc.getTextureManager().bindTexture(TEXTURE);
            GlStateManager.resetColor();
            GlStateManager.enableAlpha();
            Gui.drawModalRectWithCustomSizedTexture(10, 26, 58, 20, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof RenderGameOverlayEvent.Post && priority == EventPriority.NORMAL) {
            renderRecordingIndicator((RenderGameOverlayEvent.Post) event);
        }
    }
}
