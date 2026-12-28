package com.replaymod.recording.packet;

import com.replaymod.core.utils.Restrictions;
import com.replaymod.replaystudio.data.Marker;
import com.replaymod.replaystudio.replay.ReplayFile;
import com.replaymod.replaystudio.replay.ReplayMetaData;
import net.lax1dude.eaglercraft.v1_8.netty.ByteBuf;
import net.lax1dude.eaglercraft.v1_8.netty.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.DataWatcher;
import net.minecraft.entity.Entity;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.*;
import net.minecraft.util.ChatComponentText;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;

import java.io.DataOutputStream;
import java.io.IOException;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;
import java.util.*;

public class PacketListener {

    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final Logger logger = LogManager.getLogger();

    private static final long FLUSH_INTERVAL = 5000;

    private final ReplayFile replayFile;

    private final ResourcePackRecorder resourcePackRecorder;


    private final DataOutputStream packetOutputStream;

    private ReplayMetaData metaData;

    private boolean closed;
    private long lastFlush = System.currentTimeMillis();

    private final long startTime;
    private long lastSentPacket;
    private long timePassedWhilePaused;
    private volatile boolean serverWasPaused;

    /**
     * Used to keep track of the last metadata save job submitted to the save service and
     * as such prevents unnecessary writes.
     */
    private boolean metaDataChanged;

    public PacketListener(ReplayFile replayFile, ReplayMetaData metaData) throws IOException {
        this.replayFile = replayFile;
        this.resourcePackRecorder = new ResourcePackRecorder(replayFile);
        this.metaData = metaData;
        this.packetOutputStream = new DataOutputStream(replayFile.writePacketData());
        this.startTime = metaData.getDate();

        saveMetaData();
    }

    private void saveMetaData() {
        metaDataChanged = false;
        try {
            replayFile.writeMetaData(metaData);
        } catch (IOException e) {
            logger.error("Writing metadata:");
            logger.error(e);
        }
    }

    public void tick() {
        long now = System.currentTimeMillis();
        if (closed || now - lastFlush < FLUSH_INTERVAL) {
            return;
        }
        lastFlush = now;
        try {
            packetOutputStream.flush();
        } catch (IOException e) {
            logger.error(e);
        }
        if (metaDataChanged) {
            saveMetaData();
        }
    }

    public void save(Packet packet) {
        save(packet, null);
    }

    private void save(Packet packet, byte[] received) {
        if (closed) {
            return;
        }
        try {
            if(packet instanceof S0CPacketSpawnPlayer) {
                EaglercraftUUID uuid = ((S0CPacketSpawnPlayer) packet).getPlayer();
                Set<String> uuids = new HashSet<>(Arrays.asList(metaData.getPlayers()));
                uuids.add(uuid.toString());
                metaData.setPlayers(uuids.toArray(new String[uuids.size()]));
                metaDataChanged = true;
            }
            if (packet instanceof S46PacketSetCompressionLevel) {
                return; // Replay data is never compressed on the packet level
            }

            byte[] bytes = received != null ? received : getPacketData(packet);
            long now = System.currentTimeMillis();
            {
                if (serverWasPaused) {
                    timePassedWhilePaused = now - startTime - lastSentPacket;
                    serverWasPaused = false;
                }
                int timestamp = (int) (now - startTime - timePassedWhilePaused);
                lastSentPacket = timestamp;
                try {
                    packetOutputStream.writeInt(timestamp);
                    packetOutputStream.writeInt(bytes.length);
                    packetOutputStream.write(bytes);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        } catch(Exception e) {
            logger.error("Writing packet:", e);
        }
    }

    public void channelInactive() {
        if (closed) {
            return;
        }
        closed = true;

        metaData.setDuration((int) lastSentPacket);
        saveMetaData();

        try {
            replayFile.save();
            replayFile.close();
        } catch (IOException e) {
            logger.error("Saving replay file:");
            logger.error(e);
        }
    }

    public ResourcePackRecorder getResourcePackRecorder() {
        return resourcePackRecorder;
    }

    public void channelRead(Packet packet, byte[] bytes) {
        try {
            if (packet instanceof S0DPacketCollectItem) {
                if (mc.thePlayer != null &&
                        ((S0DPacketCollectItem) packet).getEntityID() == mc.thePlayer.getEntityId()) {
                    return;
                }
            }

            if (packet instanceof S48PacketResourcePackSend) {
                save(resourcePackRecorder.handleResourcePack((S48PacketResourcePackSend) packet));
                return;
            }

            save(packet, bytes);

            if (packet instanceof S3FPacketCustomPayload) {
                S3FPacketCustomPayload p = (S3FPacketCustomPayload) packet;
                if (Restrictions.PLUGIN_CHANNEL.equals(p.getChannelName())) {
                    save(new S40PacketDisconnect(new ChatComponentText("Please update to view this replay.")));
                }
            }
        } catch (Exception e) {
            logger.error("Handling packet for recording:");
            logger.error(e);
        }
    }

    @SuppressWarnings("unchecked")
    private byte[] getPacketData(Packet packet) throws IOException {
        if(packet instanceof S0CPacketSpawnPlayer) {
            S0CPacketSpawnPlayer p = (S0CPacketSpawnPlayer) packet;
            if (p.watcher == null) {
                p.watcher = new DataWatcher(null);
                if(p.func_148944_c() != null) {
                    for(DataWatcher.WatchableObject wo : p.func_148944_c()) {
                        p.watcher.addObject(wo.getDataValueId(), wo.getObject());
                    }
                }
            }
        }

        Integer packetId = EnumConnectionState.PLAY.getPacketId(EnumPacketDirection.CLIENTBOUND, packet);
        if (packetId == null) {
            throw new IOException("Unknown packet type:" + packet.getClass());
        }
        ByteBuf byteBuf = Unpooled.buffer();
        PacketBuffer packetBuffer = new PacketBuffer(byteBuf);
        packetBuffer.writeVarIntToBuffer(packetId);
        packet.writePacketData(packetBuffer);

        byteBuf.readerIndex(0);
        byte[] array = new byte[byteBuf.readableBytes()];
        byteBuf.readBytes(array);

        return array;
    }

    public void addMarker() {
        addMarker(null, (int) getCurrentDuration());
    }

    public void addMarker(String name, int timestamp) {
        Entity view = Minecraft.getMinecraft().getRenderViewEntity();

        Marker marker = new Marker();
        marker.setTime(timestamp);
        marker.setName(name);
        if (view != null) {
            marker.setX(view.posX);
            marker.setY(view.posY);
            marker.setZ(view.posZ);
            marker.setYaw(view.rotationYaw);
            marker.setPitch(view.rotationPitch);
        }
        // Roll is always 0
        try {
            Set<Marker> markers = replayFile.getMarkers().or(HashSet::new);
            markers.add(marker);
            replayFile.writeMarkers(markers);
        } catch (IOException e) {
            logger.error("Writing markers:");
            logger.error(e);
        }
    }

    public long getCurrentDuration() {
        return lastSentPacket;
    }

    public void setServerWasPaused() {
        this.serverWasPaused = true;
    }
}
