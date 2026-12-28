package com.replaymod.eagler;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.lax1dude.eaglercraft.v1_8.Filesystem;
import net.lax1dude.eaglercraft.v1_8.internal.IEaglerFilesystem;
import net.lax1dude.eaglercraft.v1_8.internal.vfs2.VFile2;

public class File {
    private static IEaglerFilesystem filesystem;

    private final String path;

    public File(String path) {
        this.path = VFile2.normalizePath(path);
    }

    public File(File parent, String name) {
        this(parent == null ? name : parent.path + "/" + name);
    }

    private static IEaglerFilesystem filesystem() {
        if (filesystem == null) {
            filesystem = Filesystem.getHandleFor("replaymod");
        }
        return filesystem;
    }

    private VFile2 file() {
        return VFile2.create(filesystem(), path);
    }

    public String getPath() {
        return path;
    }

    public String getName() {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    public File getParentFile() {
        int end = path.lastIndexOf('/');
        return end < 0 ? null : new File(path.substring(0, end));
    }

    public boolean isFile() {
        return file().exists();
    }

    public boolean isDirectory() {
        return !isFile() && !names().isEmpty();
    }

    public boolean exists() {
        return isFile() || isDirectory();
    }

    public long length() {
        return isFile() ? file().length() : 0;
    }

    public boolean delete() {
        return file().delete();
    }

    public void deleteAll() {
        for (File child : listFiles()) {
            child.deleteAll();
        }
        delete();
    }

    public boolean renameTo(File target) {
        return file().renameTo(VFile2.create(filesystem(), target.path));
    }

    private Set<String> names() {
        Set<String> names = new LinkedHashSet<>();
        String prefix = path + "/";
        for (String each : file().listFilenames(true)) {
            String name = each.startsWith(prefix) ? each.substring(prefix.length()) : each;
            int end = name.indexOf('/');
            names.add(end < 0 ? name : name.substring(0, end));
        }
        return names;
    }

    public File[] listFiles() {
        List<File> files = new ArrayList<>();
        for (String name : names()) {
            files.add(new File(this, name));
        }
        return files.toArray(new File[0]);
    }

    public List<File> listAll() {
        List<File> files = new ArrayList<>();
        for (String name : file().listFilenames(true)) {
            files.add(new File(name));
        }
        return files;
    }

    public String relativize(File child) {
        return child.path.substring(path.length() + 1);
    }

    public byte[] read() throws IOException {
        byte[] data = file().getAllBytes();
        if (data == null) {
            throw new FileNotFoundException(path);
        }
        return data;
    }

    public void write(byte[] data) {
        file().setAllBytes(data);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof File && ((File) o).path.equals(path);
    }

    @Override
    public int hashCode() {
        return path.hashCode();
    }

    @Override
    public String toString() {
        return path;
    }
}
