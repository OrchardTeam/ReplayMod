package com.replaymod.recording.gui;

import com.replaymod.core.ReplayMod;
import com.replaymod.eagler.VanillaButton;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.recording.packet.PacketListener;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.EventPriority;

public class GuiRecordingControls implements EventListener {
    private static final int BUTTON_EXIT_SERVER = 1;
    private static final int BUTTON_PAUSE_RESUME = 17890236;
    private static final int BUTTON_START_STOP = 17890237;

    private final ReplayMod core;
    private final PacketListener packetListener;
    private boolean paused;
    private boolean stopped;
    private int lastTimestamp;

    private GuiButton buttonPauseResume;
    private GuiButton buttonStartStop;

    public GuiRecordingControls(ReplayMod core, PacketListener packetListener, boolean autoStart) {
        this.core = core;
        this.packetListener = packetListener;

        paused = stopped = !autoStart;
    }

    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void unregister() {
        MinecraftForge.EVENT_BUS.unregister(this);
    }

    private void addMarker(String name) {
        lastTimestamp = Math.max(lastTimestamp + 1, (int) packetListener.getCurrentDuration());
        packetListener.addMarker(name, lastTimestamp);
    }

    private void pauseResume() {
        addMarker(paused ? MarkerProcessor.MARKER_NAME_END_CUT : MarkerProcessor.MARKER_NAME_START_CUT);
        paused = !paused;
        updateState();
    }

    private void startStop() {
        if (stopped) {
            paused = false;
            addMarker(MarkerProcessor.MARKER_NAME_END_CUT);
            core.printInfoToChat("replaymod.chat.recordingstarted");
        } else {
            if (!paused) {
                addMarker(MarkerProcessor.MARKER_NAME_START_CUT);
            }
            addMarker(MarkerProcessor.MARKER_NAME_SPLIT);
        }
        stopped = !stopped;
        updateState();
    }

    private void updateState() {
        buttonPauseResume.displayString = I18n.format("replaymod.gui.recording." + (paused && !stopped ? "resume" : "pause"));
        buttonStartStop.displayString = I18n.format("replaymod.gui.recording." + (stopped ? "start" : "stop"));

        buttonPauseResume.enabled = !stopped;
    }

    private void injectIntoIngameMenu(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.gui instanceof GuiIngameMenu)) {
            return;
        }
        int y = event.gui.height / 4 + 120 - 16;
        for (GuiButton button : event.buttonList) {
            if (button.id == BUTTON_EXIT_SERVER) {
                y = button.yPosition;
            }
        }
        y += 20 + 4;
        event.buttonList.add(buttonPauseResume = new VanillaButton(BUTTON_PAUSE_RESUME, event.gui.width / 2 - 100, y, 98, 20, ""));
        event.buttonList.add(buttonStartStop = new VanillaButton(BUTTON_START_STOP, event.gui.width / 2 + 2, y, 98, 20, ""));
        updateState();
    }

    private void onButton(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!(event.gui instanceof GuiIngameMenu) || !event.button.enabled) {
            return;
        }
        if (event.button.id == BUTTON_PAUSE_RESUME) {
            pauseResume();
        } else if (event.button.id == BUTTON_START_STOP) {
            startStop();
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (priority != EventPriority.NORMAL) {
            return;
        }
        if (event instanceof GuiScreenEvent.InitGuiEvent.Post) {
            injectIntoIngameMenu((GuiScreenEvent.InitGuiEvent.Post) event);
        } else if (event instanceof GuiScreenEvent.ActionPerformedEvent.Pre) {
            onButton((GuiScreenEvent.ActionPerformedEvent.Pre) event);
        }
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isStopped() {
        return stopped;
    }
}
