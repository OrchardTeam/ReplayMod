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

import com.google.common.base.Optional;
import com.google.common.io.Closeables;
import com.google.common.base.Charsets;
import com.google.common.io.CharStreams;
import com.replaymod.eagler.Images;
import org.json.JSONArray;
import org.json.JSONObject;
import com.replaymod.replaystudio.Studio;
import com.replaymod.replaystudio.data.Marker;
import com.replaymod.replaystudio.data.ModInfo;
import com.replaymod.replaystudio.data.ReplayAssetEntry;
import com.replaymod.replaystudio.io.ReplayInputStream;
import com.replaymod.replaystudio.io.ReplayOutputStream;
import com.replaymod.replaystudio.pathing.PathingRegistry;
import com.replaymod.replaystudio.pathing.path.Timeline;
import com.replaymod.replaystudio.pathing.serialize.TimelineSerialization;

import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import java.io.*;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;
import java.util.*;
import java.util.regex.Pattern;

public abstract class AbstractReplayFile implements ReplayFile {

    private static final String ENTRY_META_DATA = "metaData.json";
    private static final String ENTRY_RECORDING = "recording.tmcpr";
    private static final String ENTRY_RESOURCE_PACK = "resourcepack/%s.zip";
    private static final String ENTRY_RESOURCE_PACK_INDEX = "resourcepack/index.json";
    private static final String ENTRY_THUMB = "thumb";
    private static final String ENTRY_VISIBILITY_OLD = "visibility";
    private static final String ENTRY_VISIBILITY = "visibility.json";
    private static final String ENTRY_MARKERS = "markers.json";
    private static final String ENTRY_ASSET = "asset/%s_%s.%s";
    private static final Pattern PATTERN_ASSETS = Pattern.compile("asset/.*");
    private static final String ENTRY_MODS = "mods.json";

    private static final byte[] THUMB_MAGIC_NUMBERS = {0, 1, 1, 2, 3, 5, 8};

    protected final Studio studio;

    public AbstractReplayFile(Studio studio) throws IOException {
        this.studio = studio;
    }

    @Override
    public ReplayMetaData getMetaData() throws IOException {
        Optional<InputStream> in = get(ENTRY_META_DATA);
        if (!in.isPresent()) {
            return null;
        }
        JSONObject json = new JSONObject(readString(in.get()));
        ReplayMetaData metaData = new ReplayMetaData();
        metaData.setSingleplayer(json.optBoolean("singleplayer"));
        metaData.setServerName(json.optString("serverName", null));
        metaData.setDuration(json.optInt("duration"));
        metaData.setDate(json.optLong("date"));
        metaData.setMcVersion(json.optString("mcversion", null));
        metaData.setFileFormat(json.optString("fileFormat", null));
        metaData.setFileFormatVersion(json.optInt("fileFormatVersion"));
        metaData.setGenerator(json.optString("generator", null));
        metaData.setSelfId(json.optInt("selfId", -1));
        JSONArray players = json.optJSONArray("players");
        if (players != null) {
            String[] names = new String[players.length()];
            for (int i = 0; i < names.length; i++) {
                names[i] = players.getString(i);
            }
            metaData.setPlayers(names);
        }
        return metaData;
    }

    @Override
    public void writeMetaData(ReplayMetaData metaData) throws IOException {
        metaData.setFileFormat("MCPR");
        metaData.setFileFormatVersion(1);
        if (metaData.getGenerator() == null) {
            metaData.setGenerator("ReplayStudio v" + studio.getVersion());
        }

        try (OutputStream out = write(ENTRY_META_DATA)) {
            JSONObject root = new JSONObject();
            root.put("singleplayer", metaData.isSingleplayer());
            root.put("serverName", metaData.getServerName());
            root.put("duration", metaData.getDuration());
            root.put("date", metaData.getDate());
            root.put("mcversion", metaData.getMcVersion());
            root.put("fileFormat", metaData.getFileFormat());
            root.put("fileFormatVersion", metaData.getFileFormatVersion());
            root.put("generator", metaData.getGenerator());
            root.put("selfId", metaData.getSelfId());
            JSONArray players = new JSONArray();
            for (String player : metaData.getPlayers()) {
                players.put(player);
            }
            root.put("players", players);
            String json = root.toString();
            out.write(json.getBytes(Charsets.UTF_8));
        }
    }

    @Override
    public ReplayInputStream getPacketData() throws IOException {
        return getPacketData(studio);
    }

    @Override
    public ReplayInputStream getPacketData(Studio studio) throws IOException {
        Optional<InputStream> in = get(ENTRY_RECORDING);
        if (!in.isPresent()) {
            return null;
        }
        return new ReplayInputStream(in.get());
    }

    @Override
    public ReplayOutputStream writePacketData() throws IOException {
        return new ReplayOutputStream(write(ENTRY_RECORDING));
    }

    @Override
    public Map<Integer, String> getResourcePackIndex() throws IOException {
        Optional<InputStream> in = get(ENTRY_RESOURCE_PACK_INDEX);
        if (!in.isPresent()) {
            return null;
        }
        Map<Integer, String> index = new HashMap<>();
        JSONObject json = new JSONObject(readString(in.get()));
        for (String key : json.keySet()) {
            try {
                index.put(Integer.parseInt(key), json.getString(key));
            } catch (NumberFormatException ignored) {
            }
        }
        return index;
    }

    @Override
    public void writeResourcePackIndex(Map<Integer, String> index) throws IOException {
        try (OutputStream out = write(ENTRY_RESOURCE_PACK_INDEX)) {
            JSONObject root = new JSONObject();
            index.forEach((id, hash) -> root.put(id.toString(), hash));
            String json = root.toString();
            out.write(json.getBytes(Charsets.UTF_8));
        }
    }

    @Override
    public Optional<InputStream> getResourcePack(String hash) throws IOException {
        return get(String.format(ENTRY_RESOURCE_PACK, hash));
    }

    @Override
    public OutputStream writeResourcePack(String hash) throws IOException {
        return write(String.format(ENTRY_RESOURCE_PACK, hash));
    }

    @Override
    public Map<String, Timeline> getTimelines(PathingRegistry pathingRegistry) throws IOException {
        return new TimelineSerialization(pathingRegistry, this).load();
    }

    @Override
    public void writeTimelines(PathingRegistry pathingRegistry, Map<String, Timeline> timelines) throws IOException {
        new TimelineSerialization(pathingRegistry, this).save(timelines);
    }

    @Override
    public Optional<ImageData> getThumb() throws IOException {
        Optional<InputStream> in = get(ENTRY_THUMB);
        if (in.isPresent()) {
            int i = 7;
            while (i > 0) {
                i -= in.get().skip(i);
            }
            return Optional.of(Images.read(in.get()));
        }
        return Optional.absent();
    }

    @Override
    public void writeThumb(ImageData image) throws IOException {
        try (OutputStream out = write(ENTRY_THUMB)) {
            out.write(THUMB_MAGIC_NUMBERS);
            Images.write(image, out);
        }
    }

    @Override
    public Optional<Set<EaglercraftUUID>> getInvisiblePlayers() throws IOException {
        Optional<InputStream> in = get(ENTRY_VISIBILITY);
        if (!in.isPresent()) {
            in = get(ENTRY_VISIBILITY_OLD);
            if (!in.isPresent()) {
                return Optional.absent();
            }
        }
        Set<EaglercraftUUID> uuids = new HashSet<>();
        for (Object hidden : new JSONObject(readString(in.get())).getJSONArray("hidden")) {
            uuids.add(EaglercraftUUID.fromString(hidden.toString()));
        }
        return Optional.of(uuids);
    }

    @Override
    public void writeInvisiblePlayers(Set<EaglercraftUUID> uuids) throws IOException {
        try (OutputStream out = write(ENTRY_VISIBILITY)) {
            JSONObject root = new JSONObject();
            JSONArray array = new JSONArray();
            root.put("hidden", array);
            for (EaglercraftUUID uuid : uuids) {
                array.put(uuid.toString());
            }
            String json = root.toString();
            out.write(json.getBytes(Charsets.UTF_8));
        }
    }

    @Override
    public Optional<Set<Marker>> getMarkers() throws IOException {
        Optional<InputStream> in = get(ENTRY_MARKERS);
        if (in.isPresent()) {
            Set<Marker> markers = new HashSet<>();
            for (Object element : new JSONArray(readString(in.get()))) {
                JSONObject obj = (JSONObject) element;
                JSONObject value = obj.getJSONObject("value");
                JSONObject position = value.getJSONObject("position");
                Marker marker = new Marker();
                marker.setTime(obj.getInt("realTimestamp"));
                marker.setX(position.getDouble("x"));
                marker.setY(position.getDouble("y"));
                marker.setZ(position.getDouble("z"));
                marker.setYaw((float) position.getDouble("yaw"));
                marker.setPitch((float) position.getDouble("pitch"));
                marker.setRoll((float) position.getDouble("roll"));
                if (value.has("name")) {
                    marker.setName(value.getString("name"));
                }
                markers.add(marker);
            }
            return Optional.of(markers);
        }
        return Optional.absent();
    }

    @Override
    public void writeMarkers(Set<Marker> markers) throws IOException {
        try (OutputStream out = write(ENTRY_MARKERS)) {
            JSONArray root = new JSONArray();
            for (Marker marker : markers) {
                JSONObject entry = new JSONObject();
                JSONObject value = new JSONObject();
                JSONObject position = new JSONObject();

                entry.put("realTimestamp", marker.getTime());
                value.put("name", marker.getName() == null ? null : marker.getName());
                position.put("x", marker.getX());
                position.put("y", marker.getY());
                position.put("z", marker.getZ());
                position.put("yaw", marker.getYaw());
                position.put("pitch", marker.getPitch());
                position.put("roll", marker.getRoll());

                value.put("position", position);
                entry.put("value", value);
                root.put(entry);
            }
            out.write(root.toString().getBytes(Charsets.UTF_8));
        }
    }

    @Override
    public Collection<ReplayAssetEntry> getAssets() throws IOException {
        Map<String, InputStream> entries = getAll(PATTERN_ASSETS);
        entries.values().forEach(Closeables::closeQuietly);
        List<ReplayAssetEntry> list = new ArrayList<>();
        for (String key : entries.keySet()) {
            int delim = key.indexOf('_');
            EaglercraftUUID uuid = EaglercraftUUID.fromString(key.substring(0, delim));
            String name = key.substring(delim + 1, key.lastIndexOf('.'));
            String extension = key.substring(key.lastIndexOf('.'));
            list.add(new ReplayAssetEntry(uuid, extension, name));
        }
        return list;
    }

    @Override
    public Optional<InputStream> getAsset(EaglercraftUUID uuid) throws IOException {
        Map<String, InputStream> entries = getAll(Pattern.compile("asset/" + Pattern.quote(uuid.toString()) + "_.*"));
        if (entries.isEmpty()) {
            return Optional.absent();
        }
        return Optional.of(entries.values().iterator().next());
    }

    @Override
    public OutputStream writeAsset(ReplayAssetEntry asset) throws IOException {
        return write(String.format(ENTRY_ASSET, asset.getUuid().toString(), asset.getName(), asset.getFileExtension()));
    }

    @Override
    public void removeAsset(EaglercraftUUID uuid) throws IOException {
        Collection<ReplayAssetEntry> assets = getAssets();
        for (ReplayAssetEntry asset : assets) {
            if (asset.getUuid().equals(uuid)) {
                remove(String.format(ENTRY_ASSET, asset.getUuid().toString(), asset.getName(), asset.getFileExtension()));
            }
        }
    }

    @Override
    public Collection<ModInfo> getModInfo() throws IOException {
        Optional<InputStream> in = get(ENTRY_MODS);
        if (in.isPresent()) {
            List<ModInfo> mods = new ArrayList<>();
            for (Object element : new JSONObject(readString(in.get())).getJSONArray("requiredMods")) {
                JSONObject mod = (JSONObject) element;
                mods.add(new ModInfo(mod.getString("modID"), mod.optString("modName"), mod.optString("modVersion")));
            }
            return mods;
        }
        return Collections.emptyList();
    }

    @Override
    public void writeModInfo(Collection<ModInfo> modInfo) throws IOException {
        try (OutputStream out = write(ENTRY_MODS)) {
            JSONArray array = new JSONArray();
            for (ModInfo mod : modInfo) {
                array.put(new JSONObject().put("modID", mod.getId()).put("modName", mod.getName()).put("modVersion", mod.getVersion()));
            }
            out.write(new JSONObject().put("requiredMods", array).toString().getBytes(Charsets.UTF_8));
        }
    }

    private static String readString(InputStream in) throws IOException {
        try (Reader is = new InputStreamReader(in, Charsets.UTF_8)) {
            return CharStreams.toString(is);
        }
    }
}
