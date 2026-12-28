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
package com.replaymod.replaystudio.stream;

import com.replaymod.replaystudio.PacketData;
import com.replaymod.replaystudio.filter.StreamFilter;
import com.replaymod.replaystudio.io.ReplayInputStream;

import java.io.EOFException;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

/**
 * Sends the packets of a replay through a list of filters, each of which is active for some part of the replay.
 */
public class PacketStream {
    private final ReplayInputStream in;
    private final List<ActiveFilter> filters = new ArrayList<>();
    private final Deque<PacketData> output = new ArrayDeque<>();
    private int current;
    private long lastTimestamp;

    public PacketStream(ReplayInputStream in) {
        this.in = in;
    }

    public void addFilter(StreamFilter filter) {
        addFilter(filter, -1, -1);
    }

    public void addFilter(StreamFilter filter, long from, long to) {
        filters.add(new ActiveFilter(new FilterInfo(filter, from, to)));
    }

    public void start() {
        for (ActiveFilter filter : filters) {
            filter.info.getFilter().onStart(this);
        }
    }

    /**
     * Inserts a packet right behind the filter which is currently running.
     */
    public void insert(PacketData packet) throws IOException {
        process(packet, current + 1);
    }

    public PacketData next() throws IOException {
        while (output.isEmpty()) {
            PacketData packet;
            try {
                packet = in.readPacket();
            } catch (EOFException e) {
                return null;
            }
            lastTimestamp = packet.getTime();
            process(packet, 0);
        }
        return output.poll();
    }

    /**
     * Returns all packets which have already gone through every filter.
     */
    public Collection<PacketData> flush() {
        List<PacketData> packets = new ArrayList<>(output);
        output.clear();
        return packets;
    }

    public Collection<PacketData> end() throws IOException {
        for (int i = 0; i < filters.size(); i++) {
            end(i);
        }
        return flush();
    }

    private void process(PacketData packet, int index) throws IOException {
        if (index == filters.size()) {
            output.add(packet);
            return;
        }
        ActiveFilter filter = filters.get(index);
        FilterInfo info = filter.info;
        if (info.getTo() != -1 && packet.getTime() > info.getTo()) {
            end(index);
        }
        boolean keep = true;
        if (info.applies(packet.getTime())) {
            int previous = current;
            current = index;
            keep = info.getFilter().onPacket(this, packet);
            current = previous;
        }
        if (keep) {
            process(packet, index + 1);
        }
    }

    private void end(int index) throws IOException {
        ActiveFilter filter = filters.get(index);
        if (filter.ended) {
            return;
        }
        filter.ended = true;
        long to = filter.info.getTo();
        int previous = current;
        current = index;
        filter.info.getFilter().onEnd(this, to != -1 && to < lastTimestamp ? to : lastTimestamp);
        current = previous;
    }

    @Override
    public String toString() {
        List<FilterInfo> infos = new ArrayList<>();
        for (ActiveFilter filter : filters) {
            infos.add(filter.info);
        }
        return "PacketStream" + infos;
    }

    private static class ActiveFilter {
        private final FilterInfo info;
        private boolean ended;

        private ActiveFilter(FilterInfo info) {
            this.info = info;
        }
    }

    public static class FilterInfo {
        private final StreamFilter filter;

        private final long from;

        private final long to;

        public FilterInfo(StreamFilter filter, long from, long to) {
            this.filter = filter;
            this.from = from;
            this.to = to;
        }

        public boolean applies(long time) {
            return (from == -1 || from <= time) && (to == -1 || to >= time);
        }

        public StreamFilter getFilter() {
            return this.filter;
        }

        public long getFrom() {
            return this.from;
        }

        public long getTo() {
            return this.to;
        }

        @Override
        public String toString() {
            return "FilterInfo(filter=" + this.filter + ", from=" + this.from + ", to=" + this.to + ")";
        }
    }
}
