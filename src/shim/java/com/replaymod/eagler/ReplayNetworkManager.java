package com.replaymod.eagler;

import net.lax1dude.eaglercraft.v1_8.internal.EnumEaglerConnectionState;
import net.lax1dude.eaglercraft.v1_8.socket.EaglercraftNetworkManager;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.handshake.ServerCapabilities;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.Packet;
import net.minecraft.util.IChatComponent;

public class ReplayNetworkManager extends EaglercraftNetworkManager {
    private boolean open = true;

    public ReplayNetworkManager() {
        super("replay");
        setPluginInfo("replaymod", "2.1.0", new ServerCapabilities(0, new byte[0], null));
        setConnectionState(EnumConnectionState.PLAY);
    }

    @SuppressWarnings("unchecked")
    public void receive(Packet packet) {
        if (open) {
            packet.processPacket(nethandler);
        }
    }

    public void close() {
        open = false;
    }

    @Override
    public void connect() {
    }

    @Override
    public EnumEaglerConnectionState getConnectStatus() {
        return open ? EnumEaglerConnectionState.CONNECTED : EnumEaglerConnectionState.CLOSED;
    }

    @Override
    public void closeChannel(IChatComponent reason) {
        close();
    }

    @Override
    public void processReceivedPackets() {
    }

    @Override
    public void sendPacket(Packet packet) {
    }

    @Override
    public boolean checkDisconnected() {
        return false;
    }

    @Override
    public void injectRawFrame(byte[] data) {
    }
}
