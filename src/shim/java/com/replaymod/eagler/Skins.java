package com.replaymod.eagler;

import com.replaymod.recording.packet.PacketListener;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;
import net.lax1dude.eaglercraft.v1_8.netty.Unpooled;
import net.lax1dude.eaglercraft.v1_8.profile.CustomCape;
import net.lax1dude.eaglercraft.v1_8.profile.CustomSkin;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.lax1dude.eaglercraft.v1_8.skin_cache.ServerTextureCache;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.client.StateFlags;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.GameMessagePacket;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.client.CPacketGetOtherCapeEAG;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.client.CPacketGetOtherSkinEAG;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.client.CPacketGetSkinByURLEAG;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.server.SPacketOtherCapeCustomEAG;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.server.SPacketOtherCapePresetEAG;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.server.SPacketOtherSkinCustomV3EAG;
import net.lax1dude.eaglercraft.v1_8.socket.protocol.pkt.server.SPacketOtherSkinPresetEAG;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S3FPacketCustomPayload;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class Skins {
    public static final String CHANNEL = "REPLAY|SKIN";

    private static final Map<EaglercraftUUID, Texture> skins = new HashMap<>();
    private static final Map<EaglercraftUUID, Texture> capes = new HashMap<>();

    private Skins() {
    }

    public static void skin(EaglercraftUUID uuid, int id, byte[] pixels) {
        record(new Texture(uuid, false, id, pixels));
    }

    public static void cape(EaglercraftUUID uuid, int id, byte[] pixels) {
        record(new Texture(uuid, true, id, pixels));
    }

    public static void self() {
        EaglercraftUUID uuid = Minecraft.getMinecraft().thePlayer.getGameProfile().getId();
        if (EaglerProfile.isServerSkinOverride && EaglerProfile.overridePresetSkinId != -1) {
            skin(uuid, EaglerProfile.overridePresetSkinId, null);
        } else if (EaglerProfile.presetSkinId != -1) {
            skin(uuid, EaglerProfile.presetSkinId, null);
        } else {
            CustomSkin custom = EaglerProfile.customSkins.get(EaglerProfile.customSkinId);
            skin(uuid, custom.model.id, custom.texture);
        }
        if (EaglerProfile.isServerCapeOverride && EaglerProfile.overridePresetCapeId != -1) {
            cape(uuid, EaglerProfile.overridePresetCapeId, null);
        } else if (EaglerProfile.presetCapeId != -1) {
            cape(uuid, EaglerProfile.presetCapeId, null);
        } else {
            CustomCape custom = EaglerProfile.customCapes.get(EaglerProfile.customCapeId);
            cape(uuid, 0, custom.texture);
        }
    }

    private static void record(Texture texture) {
        PacketListener listener = ReplayHooks.listener();
        if (listener == null) {
            return;
        }
        PacketBuffer data = new PacketBuffer(Unpooled.buffer());
        data.writeLong(texture.uuid.getMostSignificantBits());
        data.writeLong(texture.uuid.getLeastSignificantBits());
        data.writeBoolean(texture.cape);
        data.writeInt(texture.id);
        if (texture.pixels != null) {
            data.writeBytes(texture.pixels);
        }
        listener.save(new S3FPacketCustomPayload(CHANNEL, data));
    }

    public static void clear() {
        skins.clear();
        capes.clear();
        StateFlags.reset();
    }

    public static void play(S3FPacketCustomPayload packet) {
        PacketBuffer data = packet.getBufferData();
        EaglercraftUUID uuid = new EaglercraftUUID(data.readLong(), data.readLong());
        boolean cape = data.readBoolean();
        int id = data.readInt();
        byte[] pixels = null;
        if (data.readableBytes() > 0) {
            pixels = new byte[data.readableBytes()];
            data.readBytes(pixels);
        }
        Texture texture = new Texture(uuid, cape, id, pixels);
        Texture old = (cape ? capes : skins).put(uuid, texture);
        NetHandlerPlayClient handler = Minecraft.getMinecraft().getNetHandler();
        if (handler == null || handler.getTextureCache() == null) {
            return;
        }
        if (old != null && (old.id != id || !Arrays.equals(old.pixels, pixels))) {
            handler.getTextureCache().dropPlayer(uuid, !cape, cape);
        }
        texture.send(handler.getTextureCache());
    }

    public static boolean request(NetHandlerPlayClient handler, GameMessagePacket packet) {
        if (!(handler.getNetworkManager() instanceof ReplayNetworkManager)) {
            return false;
        }
        Texture texture = null;
        if (packet instanceof CPacketGetOtherSkinEAG) {
            CPacketGetOtherSkinEAG request = (CPacketGetOtherSkinEAG) packet;
            texture = skins.get(new EaglercraftUUID(request.uuidMost, request.uuidLeast));
        } else if (packet instanceof CPacketGetSkinByURLEAG) {
            CPacketGetSkinByURLEAG request = (CPacketGetSkinByURLEAG) packet;
            texture = skins.get(new EaglercraftUUID(request.uuidMost, request.uuidLeast));
        } else if (packet instanceof CPacketGetOtherCapeEAG) {
            CPacketGetOtherCapeEAG request = (CPacketGetOtherCapeEAG) packet;
            texture = capes.get(new EaglercraftUUID(request.uuidMost, request.uuidLeast));
        }
        if (texture != null) {
            texture.send(handler.getTextureCache());
        }
        return true;
    }

    private static class Texture {
        private final EaglercraftUUID uuid;
        private final boolean cape;
        private final int id;
        private final byte[] pixels;

        private Texture(EaglercraftUUID uuid, boolean cape, int id, byte[] pixels) {
            this.uuid = uuid;
            this.cape = cape;
            this.id = id;
            this.pixels = pixels;
        }

        private void send(ServerTextureCache cache) {
            long most = uuid.getMostSignificantBits();
            long least = uuid.getLeastSignificantBits();
            if (cape && pixels == null) {
                cache.handlePacket(new SPacketOtherCapePresetEAG(most, least, id));
            } else if (cape) {
                cache.handlePacket(new SPacketOtherCapeCustomEAG(most, least, pixels));
            } else if (pixels == null) {
                cache.handlePacket(new SPacketOtherSkinPresetEAG(most, least, id));
            } else {
                cache.handlePacket(new SPacketOtherSkinCustomV3EAG(most, least, id, pixels));
            }
        }
    }
}
