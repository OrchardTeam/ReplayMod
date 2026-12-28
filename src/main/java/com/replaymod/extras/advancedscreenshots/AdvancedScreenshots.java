package com.replaymod.extras.advancedscreenshots;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import com.replaymod.core.ReplayMod;
import com.replaymod.core.SettingsRegistry;
import com.replaymod.extras.Extra;
import com.replaymod.replay.events.ReplayDispatchKeypressesEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraftforge.common.MinecraftForge;
import net.lax1dude.eaglercraft.v1_8.Keyboard;

public class AdvancedScreenshots implements Extra, EventListener {

    public static final SettingsRegistry.SettingKey<Boolean> SKIP_POST_SCREENSHOT_GUI =
            new SettingsRegistry.SettingKeys<>("advanced", "skipPostScreenshotGui", null, false);

    private ReplayMod mod;

    private final Minecraft mc = Minecraft.getMinecraft();

    @Override
    public void register(ReplayMod mod) {
        this.mod = mod;
        mod.getSettingsRegistry().register(SKIP_POST_SCREENSHOT_GUI);
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void onDispatchKeypresses(ReplayDispatchKeypressesEvent.Pre event) {
        int keyCode = Keyboard.getEventKey() == 0 ? Keyboard.getEventCharacter() : Keyboard.getEventKey();

        // all the conditions required to trigger a screenshot condensed in a single if statement
        if (keyCode != 0 && !Keyboard.isRepeatEvent()
                && (!(mc.currentScreen instanceof GuiControls) || ((GuiControls) mc.currentScreen).time <= mc.getSystemTime() - 20L)
                && Keyboard.getEventKeyState()
                && keyCode == mc.gameSettings.keyBindScreenshot.getKeyCode()) {

            ReplayMod.instance.runLater(() -> {
                new GuiCreateScreenshot(mod).display();
            });

            event.setCanceled(true);
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof ReplayDispatchKeypressesEvent.Pre && priority == EventPriority.NORMAL) {
            onDispatchKeypresses((ReplayDispatchKeypressesEvent.Pre) event);
        }
    }
}
