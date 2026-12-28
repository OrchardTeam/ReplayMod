package com.replaymod.editor.gui;

import com.google.common.io.ByteStreams;
import com.replaymod.eagler.File;
import com.replaymod.replaystudio.PacketData;
import com.replaymod.replaystudio.data.Marker;
import com.replaymod.replaystudio.filter.SquashFilter;
import com.replaymod.replaystudio.io.ReplayInputStream;
import com.replaymod.replaystudio.io.ReplayOutputStream;
import com.replaymod.replaystudio.replay.ReplayFile;
import com.replaymod.replaystudio.replay.ReplayMetaData;
import com.replaymod.replaystudio.replay.ZipReplayFile;
import com.replaymod.replaystudio.stream.PacketStream;
import com.replaymod.replaystudio.studio.ReplayStudio;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class MarkerProcessor {
    /**
     * Signals the start of a section which is to be cut from the replay.
     */
    public static final String MARKER_NAME_START_CUT = "_RM_START_CUT";
    /**
     * Signals the end of a section which is to be cut from the replay.
     */
    public static final String MARKER_NAME_END_CUT = "_RM_END_CUT";
    /**
     * Signals the point at which a replay is to be split into multiple replays.
     * If it is found in a section which is to be cut, that section will be cut from both replays.
     */
    public static final String MARKER_NAME_SPLIT = "_RM_SPLIT";

    private static boolean hasWork(ReplayFile replayFile) throws IOException {
        return replayFile.getMarkers().or(HashSet::new).stream().anyMatch(m -> m.getName() != null && m.getName().startsWith("_RM_"));
    }

    public static boolean producesAnyOutput(ReplayFile replayFile) throws IOException {
        return !getOutputSuffixes(replayFile).isEmpty();
    }

    private enum OutputState {
        /** A new output file has begun but not data has been written yet. */
        NotYetWriting,
        /** Currently writing data to the active output file. */
        Writing,
        /** Currently not writing data. */
        Paused,
    }

    private static List<String> getOutputSuffixes(ReplayFile inputReplayFile) throws IOException {
        List<Marker> markers = inputReplayFile.getMarkers().or(HashSet::new)
                .stream().sorted(Comparator.comparing(Marker::getTime)).collect(Collectors.toList());
        int nextSuffix = 0;
        List<String> suffixes = new ArrayList<>();
        OutputState state = OutputState.Writing;
        for (Marker marker : markers) {
            if (MARKER_NAME_START_CUT.equals(marker.getName())) {
                if (marker.getTime() == 0) {
                    // Special case: Automatic recording has been disabled
                    state = OutputState.NotYetWriting;
                } else {
                    state = OutputState.Paused;
                }
            } else if (MARKER_NAME_END_CUT.equals(marker.getName())) {
                state = OutputState.Writing;
            } else if (MARKER_NAME_SPLIT.equals(marker.getName())) {
                switch (state) {
                    case NotYetWriting:
                        break;
                    case Writing:
                        suffixes.add("_" + nextSuffix++);
                        state = OutputState.Writing;
                        break;
                    case Paused:
                        suffixes.add("_" + nextSuffix++);
                        state = OutputState.NotYetWriting;
                        break;
                }
            }
        }
        if (state != OutputState.NotYetWriting) {
            suffixes.add("_" + nextSuffix);
        }

        if (suffixes.size() == 1) {
            // If there's only one output, it can keep the name of the input
            return Collections.singletonList("");
        }
        return suffixes;
    }

    public static void apply(File file) throws IOException {
        File folder = file.getParentFile();
        String replayName = file.getName().substring(0, file.getName().lastIndexOf('.'));
        List<File> outputs = new ArrayList<>();
        try (ReplayFile inputReplayFile = new ZipReplayFile(new ReplayStudio(), file)) {
            if (!hasWork(inputReplayFile)) {
                return;
            }
            split(inputReplayFile, folder, replayName, outputs);
        }

        file.delete();
        for (File output : outputs) {
            output.renameTo(new File(folder, output.getName().substring(0, output.getName().length() - ".edit".length())));
        }
    }

    private static void split(ReplayFile inputReplayFile, File folder, String replayName, List<File> outputs) throws IOException {
        List<Marker> markers = inputReplayFile.getMarkers().or(HashSet::new)
                .stream().sorted(Comparator.comparing(Marker::getTime)).collect(Collectors.toList());
        Iterator<Marker> markerIterator = markers.iterator();
        Iterator<String> outputFileSuffixes = getOutputSuffixes(inputReplayFile).iterator();
        if (!outputFileSuffixes.hasNext()) {
            return;
        }

        SquashFilter squashFilter = new SquashFilter();
        SquashFilter cutFilter = null;
        int splitCounter = 0;
        int timeOffset = 0;
        int startCutOffset = 0;
        long lastBreak = System.currentTimeMillis();

        try (ReplayInputStream in = inputReplayFile.getPacketData()) {
            PacketData nextPacket = read(in);
            Marker nextMarker = markerIterator.next();

            while (nextPacket != null && outputFileSuffixes.hasNext()) {
                File outputFile = new File(folder, replayName + outputFileSuffixes.next() + ".mcpr.edit");
                try (ReplayFile outputReplayFile = new ZipReplayFile(new ReplayStudio(), null, outputFile)) {
                    long duration = 0;
                    Set<Marker> outputMarkers = new HashSet<>();
                    ReplayMetaData metaData = inputReplayFile.getMetaData();
                    metaData.setDate(metaData.getDate() + timeOffset);

                    try (ReplayOutputStream out = outputReplayFile.writePacketData()) {
                        if (cutFilter != null) {
                            // Nothing has been written to this file yet, so it needs everything up to this point
                            cutFilter = squashFilter;
                        } else if (splitCounter > 0) {
                            write(out, squashFilter, timeOffset, 0);
                        }
                        boolean hasFurtherOutputs = outputFileSuffixes.hasNext();

                        while (nextPacket != null) {
                            if (nextMarker != null && nextPacket.getTime() >= nextMarker.getTime()) {
                                if (MARKER_NAME_START_CUT.equals(nextMarker.getName())) {
                                    startCutOffset = nextMarker.getTime();
                                    cutFilter = new SquashFilter();
                                } else if (MARKER_NAME_END_CUT.equals(nextMarker.getName())) {
                                    timeOffset += nextMarker.getTime() - startCutOffset;
                                    if (cutFilter != null) {
                                        write(out, cutFilter, nextMarker.getTime(), nextMarker.getTime() - timeOffset);
                                        cutFilter = null;
                                    }
                                } else if (MARKER_NAME_SPLIT.equals(nextMarker.getName())) {
                                    splitCounter++;
                                    timeOffset = nextMarker.getTime();
                                    startCutOffset = timeOffset;
                                    nextMarker = markerIterator.hasNext() ? markerIterator.next() : null;
                                    break;
                                } else if (cutFilter == null) {
                                    nextMarker.setTime(nextMarker.getTime() - timeOffset);
                                    outputMarkers.add(nextMarker);
                                }
                                nextMarker = markerIterator.hasNext() ? markerIterator.next() : null;
                                continue;
                            }

                            if (hasFurtherOutputs || cutFilter == squashFilter) {
                                squashFilter.onPacket(null, nextPacket);
                            }
                            if (cutFilter == null) {
                                duration = nextPacket.getTime() - timeOffset;
                                out.write(new PacketData(duration, nextPacket.getBytes()));
                            } else if (cutFilter != squashFilter) {
                                cutFilter.onPacket(null, nextPacket);
                            }
                            nextPacket = read(in);

                            if (System.currentTimeMillis() - lastBreak > 30) {
                                Thread.sleep(1);
                                lastBreak = System.currentTimeMillis();
                            }
                        }
                    }

                    metaData.setDuration((int) duration);
                    outputReplayFile.writeMetaData(metaData);
                    outputReplayFile.writeMarkers(outputMarkers);
                    outputReplayFile.writeModInfo(inputReplayFile.getModInfo());

                    // We could filter these but ReplayStudio doesn't yet provide a nice method for determining
                    // which ones are used.
                    Map<Integer, String> resourcePackIndex = inputReplayFile.getResourcePackIndex();
                    if (resourcePackIndex != null) {
                        outputReplayFile.writeResourcePackIndex(resourcePackIndex);
                        for (String hash : new HashSet<>(resourcePackIndex.values())) {
                            try (InputStream pack = inputReplayFile.getResourcePack(hash).get();
                                 OutputStream out = outputReplayFile.writeResourcePack(hash)) {
                                ByteStreams.copy(pack, out);
                            }
                        }
                    }

                    outputReplayFile.save();
                    outputs.add(outputFile);
                }
            }
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
    }

    private static PacketData read(ReplayInputStream in) throws IOException {
        try {
            return in.readPacket();
        } catch (EOFException e) {
            return null;
        }
    }

    private static void write(ReplayOutputStream out, SquashFilter filter, long timestamp, long time) throws IOException {
        PacketStream stream = new PacketStream(null);
        stream.addFilter(filter);
        filter.onEnd(stream, timestamp);
        for (PacketData packet : stream.flush()) {
            out.write(new PacketData(time, packet.getBytes()));
        }
    }
}
