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
package com.replaymod.replaystudio.replay;

import com.google.common.base.Charsets;
import com.google.common.base.Optional;
import com.google.common.io.ByteStreams;
import com.google.common.io.Closeables;
import com.replaymod.eagler.File;
import com.replaymod.replaystudio.Studio;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class ZipReplayFile extends AbstractReplayFile {
    private static final int PART_SIZE = 256 * 1024;

    private File input;
    private final File output;

    // Temporary folder structure
    private final File tmpFiles;
    private final File changedFiles;
    private final File removedFiles;
    private final File sourceFile;

    private boolean shouldSaveInputFile;

    private final Map<String, OutputStream> outputStreams = new HashMap<>();
    private final Map<String, List<File>> changedEntries = new LinkedHashMap<>();
    private final Set<String> removedEntries = new HashSet<>();

    private byte[] zipFile;
    private final Set<String> zipEntries = new LinkedHashSet<>();

    public ZipReplayFile(Studio studio, File file) throws IOException {
        this(studio, file, file);
    }

    public ZipReplayFile(Studio studio, File input, File output) throws IOException {
        super(studio);

        tmpFiles = new File(output.getParentFile(), output.getName() + ".tmp");
        changedFiles = new File(tmpFiles, "changed");
        removedFiles = new File(tmpFiles, "removed");
        sourceFile = new File(tmpFiles, "source");

        if (input != null && input.isFile()) {
            // Save input file path in case of crash
            shouldSaveInputFile = true;
        } else if (input == null && sourceFile.isFile()) {
            // Recover input file
            input = new File(new String(sourceFile.read(), Charsets.UTF_8));
            if (!input.isFile()) {
                throw new IOException("Recovered source file no longer exists.");
            }
        }

        this.output = output;
        this.input = input;

        if (input != null && input.isFile()) {
            open(input.read());
        }

        // Try to restore any changes if we weren't able to save them last time
        for (File file : tmpFiles.listAll()) {
            String name = tmpFiles.relativize(file);
            if (name.startsWith("changed/")) {
                changedEntries.computeIfAbsent(name.substring(8, name.lastIndexOf('/')), key -> new ArrayList<>()).add(file);
            } else if (name.startsWith("removed/")) {
                removedEntries.add(name.substring(8));
            }
        }
        for (List<File> parts : changedEntries.values()) {
            parts.sort((a, b) -> Integer.compare(Integer.parseInt(a.getName()), Integer.parseInt(b.getName())));
        }
    }

    private void open(byte[] data) throws IOException {
        zipFile = data;
        zipEntries.clear();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                zipEntries.add(entry.getName());
            }
        }
    }

    private InputStream openEntry(String name) throws IOException {
        ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zipFile));
        ZipEntry entry;
        while ((entry = in.getNextEntry()) != null) {
            if (entry.getName().equals(name)) {
                return in;
            }
        }
        throw new IOException("Missing entry " + name);
    }

    /**
     * Saves the input file path to the source file in the temp folder structure.
     * @throws IOException
     */
    private void saveInputFile() throws IOException {
        if (shouldSaveInputFile) {
            sourceFile.write(input.getPath().getBytes(Charsets.UTF_8));
            shouldSaveInputFile = false;
        }
    }

    private InputStream openChanged(String entry) throws IOException {
        OutputStream open = outputStreams.get(entry);
        if (open != null) {
            open.flush();
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (File part : changedEntries.get(entry)) {
            bytes.write(part.read());
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    @Override
    public Optional<InputStream> get(String entry) throws IOException {
        if (changedEntries.containsKey(entry)) {
            return Optional.of(openChanged(entry));
        }
        if (!zipEntries.contains(entry) || removedEntries.contains(entry)) {
            return Optional.absent();
        }
        return Optional.of(openEntry(entry));
    }

    @Override
    public Map<String, InputStream> getAll(Pattern pattern) throws IOException {
        Map<String, InputStream> streams = new HashMap<>();
        for (String name : new ArrayList<>(changedEntries.keySet())) {
            if (pattern.matcher(name).matches()) {
                streams.put(name, openChanged(name));
            }
        }
        for (String name : zipEntries) {
            if (pattern.matcher(name).matches()) {
                if (!streams.containsKey(name) && !removedEntries.contains(name)) {
                    streams.put(name, openEntry(name));
                }
            }
        }
        return streams;
    }

    @Override
    public OutputStream write(String entry) throws IOException {
        saveInputFile();
        Closeables.close(outputStreams.remove(entry), true);
        List<File> old = changedEntries.remove(entry);
        if (old != null) {
            old.forEach(File::delete);
        }
        List<File> parts = new ArrayList<>();
        changedEntries.put(entry, parts);

        OutputStream out = new PartOutputStream(new File(changedFiles, entry), parts);
        outputStreams.put(entry, out);
        if (removedEntries.remove(entry)) {
            new File(removedFiles, entry).delete();
        }
        return out;
    }

    @Override
    public void remove(String entry) throws IOException {
        saveInputFile();
        Closeables.close(outputStreams.remove(entry), true);
        List<File> parts = changedEntries.remove(entry);
        if (parts != null) {
            parts.forEach(File::delete);
        }
        removedEntries.add(entry);
        new File(removedFiles, entry).write(new byte[]{1});
    }

    @Override
    public void save() throws IOException {
        if (zipFile != null && changedEntries.isEmpty() && removedEntries.isEmpty()) {
            return; // No changes, no need to save
        }
        byte[] data = pack();
        output.write(data);

        close();

        input = output;
        shouldSaveInputFile = true;
        open(data);
    }

    @Override
    public void saveTo(File target) throws IOException {
        target.write(pack());
    }

    private byte[] pack() throws IOException {
        for (OutputStream out : outputStreams.values()) {
            Closeables.close(out, false);
        }
        outputStreams.clear();

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            if (zipFile != null) {
                try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zipFile))) {
                    ZipEntry entry;
                    while ((entry = in.getNextEntry()) != null) {
                        if (!changedEntries.containsKey(entry.getName()) && !removedEntries.contains(entry.getName())) {
                            out.putNextEntry(new ZipEntry(entry.getName()));
                            ByteStreams.copy(in, out);
                            out.closeEntry();
                        }
                    }
                }
            }
            for (String name : changedEntries.keySet()) {
                out.putNextEntry(new ZipEntry(name));
                ByteStreams.copy(openChanged(name), out);
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    @Override
    public void close() throws IOException {
        zipFile = null;
        zipEntries.clear();
        for (OutputStream out : outputStreams.values()) {
            Closeables.close(out, true);
        }
        outputStreams.clear();

        for (List<File> parts : changedEntries.values()) {
            parts.forEach(File::delete);
        }
        changedEntries.clear();
        for (String removed : removedEntries) {
            new File(removedFiles, removed).delete();
        }
        removedEntries.clear();
        if (sourceFile.exists()) {
            sourceFile.delete();
        }
    }

    private static class PartOutputStream extends OutputStream {
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        private final File folder;
        private final List<File> parts;

        private PartOutputStream(File folder, List<File> parts) {
            this.folder = folder;
            this.parts = parts;
        }

        @Override
        public void write(int b) {
            buffer.write(b);
            check();
        }

        @Override
        public void write(byte[] bytes, int off, int len) {
            buffer.write(bytes, off, len);
            check();
        }

        private void check() {
            if (buffer.size() >= PART_SIZE) {
                flush();
            }
        }

        @Override
        public void flush() {
            if (buffer.size() > 0) {
                File part = new File(folder, Integer.toString(parts.size()));
                part.write(buffer.toByteArray());
                parts.add(part);
                buffer.reset();
            }
        }

        @Override
        public void close() {
            flush();
        }
    }
}
