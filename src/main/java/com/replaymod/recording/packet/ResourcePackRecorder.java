package com.replaymod.recording.packet;

import com.replaymod.replaystudio.replay.ReplayFile;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.minecraft.network.play.server.S48PacketResourcePackSend;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Records resource packs and handles incoming resource pack packets during recording.
 */
public class ResourcePackRecorder {
    private static final Logger logger = LogManager.getLogger();

    private final ReplayFile replayFile;

    private int nextRequestId;

    private final Map<String, List<Integer>> requests = new HashMap<>();

    public ResourcePackRecorder(ReplayFile replayFile) {
        this.replayFile = replayFile;
    }

    public void recordResourcePack(String hash, byte[] bytes) {
        List<Integer> requestIds = requests.remove(hash);
        if (requestIds == null) {
            return;
        }
        try {
            Map<Integer, String> index = replayFile.getResourcePackIndex();
            if (index == null) {
                index = new HashMap<>();
            }
            // Check whether it is already known, if it isn't, we have to write the resource pack ourselves
            boolean doWrite = !index.containsValue(hash);
            for (int requestId : requestIds) {
                index.put(requestId, hash);
            }
            replayFile.writeResourcePackIndex(index);
            if (doWrite) {
                try (OutputStream out = replayFile.writeResourcePack(hash)) {
                    out.write(bytes);
                }
            }
        } catch (IOException e) {
            logger.warn("Failed to save resource pack.");
            logger.warn(e);
        }
    }

    public S48PacketResourcePackSend handleResourcePack(S48PacketResourcePackSend packet) {
        int requestId = nextRequestId++;
        requests.computeIfAbsent(packet.getHash(), key -> new ArrayList<>()).add(requestId);
        return new S48PacketResourcePackSend("replay://" + requestId, "");
    }
}
