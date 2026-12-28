/*
 * This file is part of ReplayStudio, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2016 johni0702 <https://github.com/johni0702>
 * Copyright (c) contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.replaymod.replaystudio.filter;

import com.replaymod.replaystudio.PacketData;
import com.replaymod.replaystudio.Studio;
import com.replaymod.replaystudio.stream.PacketStream;
import net.lax1dude.eaglercraft.v1_8.netty.Unpooled;
import net.minecraft.network.PacketBuffer;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Combines all packets of its part of the replay into as few as possible which lead to the same state of the world.
 */
public class SquashFilter extends StreamFilterBase {

    private static final int JOIN_GAME = 0x01;
    private static final int RESPAWN = 0x07;
    private static final int DESTROY_ENTITIES = 0x13;
    private static final int ENTITY_MOVE = 0x15;
    private static final int ENTITY_LOOK = 0x16;
    private static final int ENTITY_MOVE_LOOK = 0x17;
    private static final int ENTITY_TELEPORT = 0x18;
    private static final int EXPERIENCE = 0x1F;
    private static final int CHUNK = 0x21;
    private static final int MULTI_BLOCK_CHANGE = 0x22;
    private static final int BLOCK_CHANGE = 0x23;
    private static final int CHUNK_BULK = 0x26;
    private static final int EXPLOSION = 0x27;
    private static final int GAME_STATE = 0x2B;
    private static final int CLOSE_WINDOW = 0x2E;
    private static final int SET_SLOT = 0x2F;
    private static final int WINDOW_ITEMS = 0x30;
    private static final int ABILITIES = 0x39;
    private static final int DIFFICULTY = 0x41;

    private static class Entity {
        private final List<PacketData> packets = new ArrayList<>();
        private long lastTimestamp;
        private boolean teleported;
        private int x, y, z;
        private int dx, dy, dz;
        private boolean rotated;
        private byte yaw, pitch;
        private boolean onGround;
    }

    private final List<PacketData> unhandled = new ArrayList<>();
    private final Map<Integer, Entity> entities = new LinkedHashMap<>();
    private final Map<Integer, PacketData> mainInventoryChanges = new HashMap<>();
    private final List<PacketData> currentWorld = new ArrayList<>();
    private final List<PacketData> currentWindow = new ArrayList<>();
    private final Map<Long, Chunk> chunks = new LinkedHashMap<>();
    private final Map<Long, Long> unloadedChunks = new HashMap<>();

    private final Map<Long, Map<Integer, Integer>> looseBlocks = new LinkedHashMap<>();
    private final Map<Integer, PacketData> destroyed = new LinkedHashMap<>();

    private long lastTimestamp;

    private boolean joined;
    private boolean respawned;
    private int playerId;
    private int hardcore;
    private int maxPlayers;
    private boolean reducedDebugInfo;
    private int gameMode = -1;
    private int dimension;
    private int difficulty = -1;
    private String worldType;
    private PacketData mainInventory;
    private PacketData experience;
    private PacketData abilities;

    @Override
    public String getName() {
        return "squash";
    }

    @Override
    public void init(Studio studio, JSONObject config) {

    }

    @Override
    public void onStart(PacketStream stream) {

    }

    @Override
    public boolean onPacket(PacketStream stream, PacketData data) throws IOException {
        PacketBuffer in = new PacketBuffer(Unpooled.buffer(data.getBytes(), data.getBytes().length).writerIndex(data.getBytes().length));
        lastTimestamp = data.getTime();
        int id = in.readVarIntFromBuffer();
        switch (id) {
            case 0x2A: // Particles
            case 0x28: // Effects
            case 0x29: // Sounds
            case 0x32: // Transaction
            case 0x42: // Combat
                return false;

            // Entities
            case 0x0D: { // Collect item
                int item = in.readVarIntFromBuffer();
                entity(item).packets.add(data);
                return false;
            }
            case 0x1B: // Attach
                in.readInt();
                entity(in.readInt());
                in.readerIndex(in.readerIndex() - 8);
                entity(in.readInt()).packets.add(data);
                return false;
            case DESTROY_ENTITIES:
                for (int i = in.readVarIntFromBuffer(); i > 0; i--) {
                    int entity = in.readVarIntFromBuffer();
                    entities.remove(entity);
                    PacketBuffer out = packet(DESTROY_ENTITIES);
                    out.writeVarIntToBuffer(1);
                    out.writeVarIntToBuffer(entity);
                    destroyed.put(entity, new PacketData(lastTimestamp, bytes(out)));
                }
                return false;
            case 0x1A: // Status
                entity(in.readInt()).packets.add(data);
                return false;
            case 0x04: case 0x0A: case 0x0B: case 0x0C: case 0x0E: case 0x0F: case 0x10: case 0x11: case 0x12: case 0x14:
            case 0x19: case 0x1C: case 0x1D: case 0x1E: case 0x20: case 0x25: case 0x2C: case 0x43: case 0x49:
                entity(in.readVarIntFromBuffer()).packets.add(data);
                return false;
            case ENTITY_MOVE:
            case ENTITY_LOOK:
            case ENTITY_MOVE_LOOK: {
                Entity entity = entity(in.readVarIntFromBuffer());
                if (id != ENTITY_LOOK) {
                    entity.dx += in.readByte();
                    entity.dy += in.readByte();
                    entity.dz += in.readByte();
                }
                if (id != ENTITY_MOVE) {
                    entity.rotated = true;
                    entity.yaw = in.readByte();
                    entity.pitch = in.readByte();
                }
                entity.onGround = in.readBoolean();
                return false;
            }
            case ENTITY_TELEPORT: {
                Entity entity = entity(in.readVarIntFromBuffer());
                entity.teleported = true;
                entity.x = in.readInt();
                entity.y = in.readInt();
                entity.z = in.readInt();
                entity.dx = entity.dy = entity.dz = 0;
                entity.rotated = true;
                entity.yaw = in.readByte();
                entity.pitch = in.readByte();
                entity.onGround = in.readBoolean();
                return false;
            }

            // World
            case GAME_STATE: {
                int reason = in.readUnsignedByte();
                float value = in.readFloat();
                if (reason == 3) {
                    gameMode = (int) value;
                } else {
                    unhandled.add(data);
                }
                return false;
            }
            case EXPERIENCE:
                experience = data;
                return false;
            case ABILITIES:
                abilities = data;
                return false;
            case DIFFICULTY:
                difficulty = in.readUnsignedByte();
                return false;
            case JOIN_GAME: {
                joined = true;
                playerId = in.readInt();
                int mode = in.readUnsignedByte();
                hardcore = mode & 8;
                gameMode = mode & 7;
                dimension = in.readByte();
                difficulty = in.readUnsignedByte();
                maxPlayers = in.readUnsignedByte();
                worldType = in.readStringFromBuffer(16);
                reducedDebugInfo = in.readBoolean();
                clearWorld();
                return false;
            }
            case RESPAWN:
                respawned = true;
                dimension = in.readInt();
                difficulty = in.readUnsignedByte();
                gameMode = in.readUnsignedByte();
                worldType = in.readStringFromBuffer(16);
                clearWorld();
                return false;
            case CHUNK: {
                int x = in.readInt();
                int z = in.readInt();
                boolean full = in.readBoolean();
                int mask = in.readShort() & 0xFFFF;
                int length = in.readVarIntFromBuffer();
                if (full && mask == 0) {
                    chunks.remove(key(x, z));
                    looseBlocks.remove(key(x, z));
                    unloadedChunks.put(key(x, z), lastTimestamp);
                } else if (mask != 0) {
                    int sections = Integer.bitCount(mask);
                    boolean sky = (length - (full ? 256 : 0)) / sections >= 12288;
                    chunk(x, z).update(in, full, mask, sky);
                }
                return false;
            }
            case CHUNK_BULK: {
                boolean sky = in.readBoolean();
                int count = in.readVarIntFromBuffer();
                int[] x = new int[count];
                int[] z = new int[count];
                int[] mask = new int[count];
                for (int i = 0; i < count; i++) {
                    x[i] = in.readInt();
                    z[i] = in.readInt();
                    mask[i] = in.readShort() & 0xFFFF;
                }
                for (int i = 0; i < count; i++) {
                    chunk(x[i], z[i]).update(in, true, mask[i], sky);
                }
                return false;
            }
            case BLOCK_CHANGE: {
                long pos = in.readLong();
                updateBlock((int) (pos >> 38), (int) (pos >> 26) & 0xFFF, (int) (pos << 38 >> 38), in.readVarIntFromBuffer());
                return false;
            }
            case MULTI_BLOCK_CHANGE: {
                int x = in.readInt() << 4;
                int z = in.readInt() << 4;
                for (int i = in.readVarIntFromBuffer(); i > 0; i--) {
                    int pos = in.readShort() & 0xFFFF;
                    updateBlock(x + (pos >> 12), pos & 0xFF, z + (pos >> 8 & 15), in.readVarIntFromBuffer());
                }
                return false;
            }
            case EXPLOSION: {
                int x = (int) in.readFloat();
                int y = (int) in.readFloat();
                int z = (int) in.readFloat();
                in.readFloat();
                for (int i = in.readInt(); i > 0; i--) {
                    updateBlock(x + in.readByte(), y + in.readByte(), z + in.readByte(), 0);
                }
                return false;
            }
            case 0x03: case 0x05: case 0x08: case 0x24: case 0x33: case 0x35: case 0x44:
                currentWorld.add(data);
                return false;

            // Windows
            case CLOSE_WINDOW:
                currentWindow.clear();
                return false;
            case 0x2D:
            case 0x31:
                currentWindow.add(data);
                return false;
            case WINDOW_ITEMS:
                if (in.readUnsignedByte() == 0) {
                    mainInventory = data;
                    mainInventoryChanges.clear();
                } else {
                    currentWindow.add(data);
                }
                return false;
            case SET_SLOT:
                if (in.readByte() == 0) {
                    mainInventoryChanges.put((int) in.readShort(), data);
                } else {
                    currentWindow.add(data);
                }
                return false;

            default:
                unhandled.add(data);
                return false;
        }
    }

    private Entity entity(int id) {
        Entity entity = entities.computeIfAbsent(id, key -> new Entity());
        entity.lastTimestamp = lastTimestamp;
        return entity;
    }

    private void clearWorld() {
        currentWorld.clear();
        chunks.clear();
        unloadedChunks.clear();
        looseBlocks.clear();
        destroyed.clear();
        currentWindow.clear();
        entities.clear();
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    private Chunk chunk(int x, int z) {
        unloadedChunks.remove(key(x, z));
        Chunk chunk = chunks.computeIfAbsent(key(x, z), key -> new Chunk(x, z));
        Map<Integer, Integer> blocks = looseBlocks.remove(key(x, z));
        if (blocks != null) {
            chunk.blocks.putAll(blocks);
        }
        return chunk;
    }

    private void updateBlock(int x, int y, int z, int state) {
        Chunk chunk = chunks.get(key(x >> 4, z >> 4));
        if (y >= 0 && y < 256) {
            Map<Integer, Integer> blocks = chunk != null ? chunk.blocks
                    : looseBlocks.computeIfAbsent(key(x >> 4, z >> 4), key -> new LinkedHashMap<>());
            blocks.put(y << 8 | (z & 15) << 4 | x & 15, state);
        }
    }

    @Override
    public void onEnd(PacketStream stream, long timestamp) throws IOException {
        if (joined || respawned) {
            PacketBuffer out = packet(joined ? JOIN_GAME : RESPAWN);
            if (joined) {
                out.writeInt(playerId);
                out.writeByte(gameMode | hardcore);
                out.writeByte(dimension);
                out.writeByte(difficulty);
                out.writeByte(maxPlayers);
                out.writeString(worldType);
                out.writeBoolean(reducedDebugInfo);
            } else {
                out.writeInt(dimension);
                out.writeByte(difficulty);
                out.writeByte(gameMode);
                out.writeString(worldType);
            }
            add(stream, timestamp, out);
        } else {
            if (difficulty != -1) {
                PacketBuffer out = packet(DIFFICULTY);
                out.writeByte(difficulty);
                add(stream, timestamp, out);
            }
            if (gameMode != -1) {
                PacketBuffer out = packet(GAME_STATE);
                out.writeByte(3);
                out.writeFloat(gameMode);
                add(stream, timestamp, out);
            }
        }

        for (Map.Entry<Long, Long> e : unloadedChunks.entrySet()) {
            PacketBuffer out = packet(CHUNK);
            out.writeInt((int) (e.getKey() >> 32));
            out.writeInt((int) (long) e.getKey());
            out.writeBoolean(true);
            out.writeShort(0);
            out.writeVarIntToBuffer(0);
            add(stream, timestamp, out);
        }
        for (Chunk chunk : chunks.values()) {
            chunk.write(stream, timestamp);
        }
        for (Map.Entry<Long, Map<Integer, Integer>> e : looseBlocks.entrySet()) {
            writeBlocks(stream, timestamp, (int) (e.getKey() >> 32), (int) (long) e.getKey(), e.getValue());
        }

        List<PacketData> result = new ArrayList<>(unhandled);
        result.addAll(destroyed.values());
        result.addAll(currentWorld);
        result.addAll(currentWindow);
        if (mainInventory != null) {
            result.add(mainInventory);
        }
        result.addAll(mainInventoryChanges.values());
        if (experience != null) {
            result.add(experience);
        }
        if (abilities != null) {
            result.add(abilities);
        }
        for (Map.Entry<Integer, Entity> e : entities.entrySet()) {
            Entity entity = e.getValue();
            result.addAll(entity.packets);
            if (entity.teleported) {
                PacketBuffer out = packet(ENTITY_TELEPORT);
                out.writeVarIntToBuffer(e.getKey());
                out.writeInt(entity.x + entity.dx);
                out.writeInt(entity.y + entity.dy);
                out.writeInt(entity.z + entity.dz);
                out.writeByte(entity.yaw);
                out.writeByte(entity.pitch);
                out.writeBoolean(entity.onGround);
                result.add(new PacketData(entity.lastTimestamp, bytes(out)));
                continue;
            }
            int dx = entity.dx;
            int dy = entity.dy;
            int dz = entity.dz;
            while (dx != 0 || dy != 0 || dz != 0) {
                int mx = within(dx);
                int my = within(dy);
                int mz = within(dz);
                dx -= mx;
                dy -= my;
                dz -= mz;
                PacketBuffer out = packet(ENTITY_MOVE);
                out.writeVarIntToBuffer(e.getKey());
                out.writeByte(mx);
                out.writeByte(my);
                out.writeByte(mz);
                out.writeBoolean(entity.onGround);
                result.add(new PacketData(entity.lastTimestamp, bytes(out)));
            }
            if (entity.rotated) {
                PacketBuffer out = packet(ENTITY_LOOK);
                out.writeVarIntToBuffer(e.getKey());
                out.writeByte(entity.yaw);
                out.writeByte(entity.pitch);
                out.writeBoolean(entity.onGround);
                result.add(new PacketData(entity.lastTimestamp, bytes(out)));
            }
        }

        result.sort((e1, e2) -> Long.compare(e1.getTime(), e2.getTime()));
        for (PacketData data : result) {
            stream.insert(new PacketData(timestamp, data.getBytes()));
        }
    }

    private static int within(int value) {
        return Math.max(Byte.MIN_VALUE, Math.min(Byte.MAX_VALUE, value));
    }

    private static PacketBuffer packet(int id) {
        PacketBuffer out = new PacketBuffer(Unpooled.buffer());
        out.writeVarIntToBuffer(id);
        return out;
    }

    private static byte[] bytes(PacketBuffer buffer) {
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        return bytes;
    }

    private static void add(PacketStream stream, long timestamp, PacketBuffer out) throws IOException {
        stream.insert(new PacketData(timestamp, bytes(out)));
    }

    private static void writeBlocks(PacketStream stream, long timestamp, int x, int z, Map<Integer, Integer> blocks) throws IOException {
        for (Map.Entry<Integer, Integer> e : blocks.entrySet()) {
            int pos = e.getKey();
            long bx = (x << 4) + (pos & 15);
            long by = pos >> 8;
            long bz = (z << 4) + (pos >> 4 & 15);
            PacketBuffer out = packet(BLOCK_CHANGE);
            out.writeLong((bx & 0x3FFFFFF) << 38 | by << 26 | bz & 0x3FFFFFF);
            out.writeVarIntToBuffer(e.getValue());
            add(stream, timestamp, out);
        }
    }

    private static class Chunk {
        
        private final int x;
        private final int z;
        private final byte[][] states = new byte[16][];
        private final byte[][] blockLight = new byte[16][];
        private final byte[][] skyLight = new byte[16][];
        private byte[] biomes;
        private final Map<Integer, Integer> blocks = new LinkedHashMap<>();

        private Chunk(int x, int z) {
            
            this.x = x;
            this.z = z;
        }

        private void update(PacketBuffer in, boolean full, int mask, boolean sky) {
            if (full) {
                Arrays.fill(states, null);
                Arrays.fill(blockLight, null);
                Arrays.fill(skyLight, null);
                blocks.clear();
            } else {
                blocks.keySet().removeIf(pos -> (mask >> (pos >> 12) & 1) != 0);
            }
            read(in, states, mask, 8192);
            read(in, blockLight, mask, 2048);
            if (sky) {
                read(in, skyLight, mask, 2048);
            }
            if (full) {
                biomes = new byte[256];
                in.readBytes(biomes);
            }
        }

        private static void read(PacketBuffer in, byte[][] target, int mask, int size) {
            for (int i = 0; i < 16; i++) {
                if ((mask >> i & 1) != 0) {
                    target[i] = new byte[size];
                    in.readBytes(target[i]);
                }
            }
        }

        private void write(PacketStream stream, long timestamp) throws IOException {
            int mask = 0;
            for (int i = 0; i < 16; i++) {
                if (states[i] != null) {
                    mask |= 1 << i;
                }
            }
            PacketBuffer data = new PacketBuffer(Unpooled.buffer());
            for (byte[][] part : new byte[][][]{states, blockLight, skyLight}) {
                for (byte[] section : part) {
                    if (section != null) {
                        data.writeBytes(section);
                    }
                }
            }
            if (biomes != null) {
                data.writeBytes(biomes);
            }
            PacketBuffer out = packet(CHUNK);
            out.writeInt(x);
            out.writeInt(z);
            out.writeBoolean(biomes != null);
            out.writeShort(mask);
            byte[] bytes = bytes(data);
            out.writeVarIntToBuffer(bytes.length);
            out.writeBytes(bytes);
            add(stream, timestamp, out);
            writeBlocks(stream, timestamp, x, z, blocks);
        }
    }
}
