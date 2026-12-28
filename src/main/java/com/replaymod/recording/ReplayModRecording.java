package com.replaymod.recording;

import com.replaymod.core.ReplayMod;
import com.replaymod.core.utils.Restrictions;
import com.replaymod.recording.handler.ConnectionEventHandler;
import com.replaymod.recording.handler.GuiHandler;
import com.replaymod.recording.handler.RecordingEventHandler;
import com.replaymod.recording.packet.PacketListener;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.lax1dude.eaglercraft.v1_8.socket.EaglercraftNetworkManager;
import net.lax1dude.eaglercraft.v1_8.Keyboard;
import net.lax1dude.eaglercraft.v1_8.internal.KeyboardConstants;

public class ReplayModRecording {
    public static final String MOD_ID = "replaymod-recording";

    public static ReplayModRecording instance = new ReplayModRecording();

    private ReplayMod core;

    private Logger logger;

    private ConnectionEventHandler connectionEventHandler;

    public void preInit() {
        logger = LogManager.getLogger(MOD_ID);
        core = ReplayMod.instance;

        core.getSettingsRegistry().register(Setting.ALL);

        core.getKeyBindingRegistry().registerKeyBinding("replaymod.input.marker", KeyboardConstants.KEY_M, new Runnable() {
            @Override
            public void run() {
                PacketListener packetListener = connectionEventHandler.getPacketListener();
                if (packetListener != null) {
                    packetListener.addMarker();
                    core.printInfoToChat("replaymod.chat.addedmarker");
                }
            }
        });
    }

    public void init() {
        EventBus bus = FMLCommonHandler.instance().bus();
        bus.register(connectionEventHandler = new ConnectionEventHandler(logger, core));

        new GuiHandler(core).register();

    }


    public void initiateRecording(EaglercraftNetworkManager networkManager) {
        connectionEventHandler.onConnectedToServerEvent(networkManager);
    }

    public PacketListener getPacketListener() {
        return connectionEventHandler.getPacketListener();
    }

    public RecordingEventHandler getEventHandler() {
        return connectionEventHandler == null ? null : connectionEventHandler.getRecordingEventHandler();
    }
}
