package com.replaymod.eagler;

import com.google.common.base.Optional;
import com.google.common.io.ByteStreams;
import com.replaymod.recording.packet.PacketListener;
import com.replaymod.replaystudio.replay.ReplayFile;
import net.lax1dude.eaglercraft.v1_8.internal.vfs2.VFile2;
import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerFolderResourcePack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.network.play.server.S48PacketResourcePackSend;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ResourcePacks {
    private static final String FOLDER = EaglerFolderResourcePack.SERVER_RESOURCE_PACKS;

    private static String downloadedHash;
    private static byte[] downloaded;
    private static String playing;

    private ResourcePacks() {
    }

    public static void downloaded(String hash, byte[] data) {
        if (ReplayHooks.listener() != null) {
            downloadedHash = hash;
            downloaded = data;
        }
    }

    public static void installed(String hash) {
        byte[] data = hash.equals(downloadedHash) ? downloaded : null;
        downloadedHash = null;
        downloaded = null;
        PacketListener listener = ReplayHooks.listener();
        if (listener == null) {
            return;
        }
        try {
            listener.getResourcePackRecorder().recordResourcePack(hash, data != null ? data : pack(hash));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static byte[] pack(String hash) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        String root = new VFile2(FOLDER, hash).getPath() + "/";
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            for (VFile2 file : new VFile2(FOLDER, hash).listFiles(true)) {
                byte[] data = file.getAllBytes();
                if (data != null) {
                    out.putNextEntry(new ZipEntry(file.getPath().substring(root.length())));
                    out.write(data);
                    out.closeEntry();
                }
            }
        }
        return bytes.toByteArray();
    }

    public static void clear() {
        playing = null;
    }

    public static void play(ReplayFile replay, S48PacketResourcePackSend packet) throws IOException {
        if (!packet.getURL().startsWith("replay://") || !EaglerFolderResourcePack.isSupported()) {
            return;
        }
        Map<Integer, String> index = replay.getResourcePackIndex();
        String hash = index == null ? null : index.get(Integer.parseInt(packet.getURL().substring("replay://".length())));
        ResourcePackRepository repository = Minecraft.getMinecraft().getResourcePackRepository();
        if (hash == null || hash.equals(playing) && repository.getResourcePackInstance() != null) {
            return;
        }
        EaglerFolderResourcePack pack = null;
        for (EaglerFolderResourcePack known : EaglerFolderResourcePack.getFolderResourcePacks(FOLDER)) {
            if (known.getDisplayName().equals(hash)) {
                pack = known;
            }
        }
        if (pack == null) {
            Optional<InputStream> data = replay.getResourcePack(hash);
            if (!data.isPresent()) {
                return;
            }
            pack = EaglerFolderResourcePack.importResourcePack(hash, FOLDER, ByteStreams.toByteArray(data.get()));
        }
        playing = hash;
        repository.setServerPack(pack);
    }
}
