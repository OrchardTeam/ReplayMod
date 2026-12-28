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
package com.replaymod.replaystudio.util;

import com.replaymod.replaystudio.PacketData;
import com.replaymod.replaystudio.io.ReplayInputStream;
import com.replaymod.replaystudio.replay.ReplayFile;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Tracks the position of entities.
 */
public class EntityPositionTracker {
    private final ReplayFile replayFile;

    private volatile Map<Integer, NavigableMap<Long, Location>> entityPositions;

    public EntityPositionTracker(ReplayFile replayFile) {
        this.replayFile = replayFile;
    }

    /**
     * Load the entity positions from the packet data.
     * @param progressMonitor Called with the current progress [0, 1] or not at all
     * @throws IOException if an i/o error occurs
     */
    public void load(Consumer<Double> progressMonitor) throws IOException {
        int replayLength = Math.max(1, replayFile.getMetaData().getDuration());
        Map<Integer, NavigableMap<Long, Location>> entityPositions = new HashMap<>();
        long lastBreak = System.currentTimeMillis();
        try (ReplayInputStream in = replayFile.getPacketData()) {
            while (true) {
                PacketData packet = in.readPacket();
                update(entityPositions, packet);

                if (System.currentTimeMillis() - lastBreak > 8) {
                    progressMonitor.accept(Math.min(1, (double) packet.getTime() / replayLength));
                    Thread.sleep(8);
                    lastBreak = System.currentTimeMillis();
                }
            }
        } catch (EOFException e) {
            this.entityPositions = entityPositions;
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
    }

    private static void update(Map<Integer, NavigableMap<Long, Location>> entityPositions, PacketData packet) {
        ByteBuffer data = ByteBuffer.wrap(packet.getBytes());
        int type = readVarInt(data);
        if (type != 0x0C && type != 0x0E && type != 0x0F && (type < 0x15 || type > 0x18)) {
            return;
        }
        NavigableMap<Long, Location> positions = entityPositions.computeIfAbsent(readVarInt(data), id -> new TreeMap<>());
        Location old = positions.isEmpty() ? null : positions.lastEntry().getValue();
        Location location;
        if (type < 0x15 || type == 0x18) {
            data.position(data.position() + (type == 0x0C ? 16 : type == 0x18 ? 0 : 1));
            double x = data.getInt() / 32.0;
            double y = data.getInt() / 32.0;
            double z = data.getInt() / 32.0;
            float first = angle(data);
            float second = angle(data);
            location = type == 0x0E ? new Location(x, y, z, second, first) : new Location(x, y, z, first, second);
        } else if (old == null) {
            return;
        } else {
            double x = old.getX();
            double y = old.getY();
            double z = old.getZ();
            if (type != 0x16) {
                x += data.get() / 32.0;
                y += data.get() / 32.0;
                z += data.get() / 32.0;
            }
            location = type == 0x15 ? new Location(x, y, z, old.getYaw(), old.getPitch()) : new Location(x, y, z, angle(data), angle(data));
        }
        positions.put(packet.getTime(), location);
    }

    private static float angle(ByteBuffer data) {
        return data.get() * 360 / 256f;
    }

    private static int readVarInt(ByteBuffer data) {
        int value = 0;
        for (int shift = 0; ; shift += 7) {
            byte part = data.get();
            value |= (part & 127) << shift;
            if (part >= 0) {
                return value;
            }
        }
    }

    /**
     * @param entityID The ID of the entity
     * @param timestamp The timestamp
     * @return The position of the specified entity at the given timestamp
     *          or {@code null} if the entity hasn't yet been spawned at that timestamp
     * @throws IllegalStateException if {@link #load(Consumer)} hasn't been called or hasn't finished yet.
     */
    public Location getEntityPositionAtTimestamp(int entityID, long timestamp) {
        if (entityPositions == null) {
            throw new IllegalStateException("Not yet initialized.");
        }

        NavigableMap<Long, Location> positions = entityPositions.get(entityID);
        if (positions == null) {
            return null;
        }
        Map.Entry<Long, Location> lower = positions.floorEntry(timestamp);
        Map.Entry<Long, Location> higher = positions.higherEntry(timestamp);
        if (lower == null || higher == null) {
            return null;
        }
        double r = (double) (timestamp - lower.getKey()) / (higher.getKey() - lower.getKey());
        Location l = lower.getValue();
        Location h = higher.getValue();
        return new Location(
                l.getX() + (h.getX() - l.getX()) * r,
                l.getY() + (h.getY() - l.getY()) * r,
                l.getZ() + (h.getZ() - l.getZ()) * r,
                l.getYaw() + (h.getYaw() - l.getYaw()) * (float) r,
                l.getPitch() + (h.getPitch() - l.getPitch()) * (float) r
        );
    }
}