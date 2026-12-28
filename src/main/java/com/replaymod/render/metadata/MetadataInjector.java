package com.replaymod.render.metadata;

import com.google.common.primitives.Bytes;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import static com.replaymod.render.ReplayModRender.LOGGER;

public class MetadataInjector {

    private static final String STITCHING_SOFTWARE = "Minecraft ReplayMod";

    /*
     * The Spherical XML is a modified version of https://github.com/google/spatial-media/tree/master/360-Videos-Metadata
     */
    private static final String SPHERICAL_XML_HEADER =
            "<?xml version=\"1.0\"?> " +
            "<rdf:SphericalVideo xmlns:rdf=" +
            "\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" xmlns:GSpherical=\"http://ns.google.com/videos/1.0/spherical/\"> ";
    private static final String SPHERICAL_XML_CONTENTS =
            "<GSpherical:Spherical>true</GSpherical:Spherical> " +
            "<GSpherical:Stitched>true</GSpherical:Stitched> " +
            "<GSpherical:StitchingSoftware>"+STITCHING_SOFTWARE+"</GSpherical:StitchingSoftware> " +
            "<GSpherical:ProjectionType>equirectangular</GSpherical:ProjectionType> ";
    private static final String STEREO_XML_CONTENTS = "<GSpherical:StereoMode>top-bottom</GSpherical:StereoMode>";
    private static final String SPHERICAL_XML_FOOTER = "</rdf:SphericalVideo>";

    private static final String XML_360_METADATA = SPHERICAL_XML_HEADER + SPHERICAL_XML_CONTENTS + SPHERICAL_XML_FOOTER;
    private static final String XML_ODS_METADATA = SPHERICAL_XML_HEADER + SPHERICAL_XML_CONTENTS
            + STEREO_XML_CONTENTS + SPHERICAL_XML_FOOTER;

    /**
     * These bytes are taken from the variable 'spherical_uuid_id'
     * in https://github.com/google/spatial-media/tree/master/360-Videos-Metadata
     */
    private static final byte[] UUID_BYTES = new byte[] {
            (byte)0xff, (byte)0xcc, (byte)0x82, (byte)0x63,
            (byte)0xf8, (byte)0x55, (byte)0x4a, (byte)0x93,
            (byte)0x88, (byte)0x14, (byte)0x58, (byte)0x7a,
            (byte)0x02, (byte)0x52, (byte)0x1f, (byte)0xdd
    };

    private static final byte[] BYTES_360_METADATA = Bytes.concat(UUID_BYTES, XML_360_METADATA.getBytes(StandardCharsets.UTF_8));
    private static final byte[] BYTES_ODS_METADATA = Bytes.concat(UUID_BYTES, XML_ODS_METADATA.getBytes(StandardCharsets.UTF_8));

    public static byte[] inject360Metadata(byte[] video) {
        return writeMetadata(video, BYTES_360_METADATA);
    }

    public static byte[] injectODSMetadata(byte[] video) {
        return writeMetadata(video, BYTES_ODS_METADATA);
    }

    private static byte[] writeMetadata(byte[] video, byte[] metadata) {
        try {
            ByteBuffer in = ByteBuffer.wrap(video);

            //first, get the "moov" box from the mp4
            int moov = getBoxByName(in, 0, video.length, "moov");
            if (moov < 0) throw new IllegalArgumentException("Could not find moov box");

            //get the Movie Track to which we will add the Metadata
            int trak = getBoxByName(in, moov + 8, moov + in.getInt(moov), "trak");
            if (trak < 0) throw new IllegalArgumentException("Could not find trak box inside moov box");

            //add the Metadata UserBox to the Movie Track
            int size = metadata.length + 8;
            int end = trak + in.getInt(trak);
            ByteBuffer out = ByteBuffer.wrap(new byte[video.length + size]);
            out.put(video, 0, end);
            out.putInt(size);
            out.put("uuid".getBytes(StandardCharsets.US_ASCII));
            out.put(metadata);
            out.put(video, end, video.length - end);
            out.putInt(moov, in.getInt(moov) + size);
            out.putInt(trak, in.getInt(trak) + size);

            //finally, move the offsets of all chunks which are now further back in the file
            moveChunks(out, moov + 8, moov + out.getInt(moov), end, size);
            return out.array();
        } catch (Exception e) {
            LOGGER.error("360 Degree Metadata couldn't be injected");
            LOGGER.error(e);
            return video;
        }
    }

    private static void moveChunks(ByteBuffer data, int start, int end, int from, int by) {
        for (int box = start; box < end; box += data.getInt(box)) {
            switch (getName(data, box)) {
                case "trak":
                case "mdia":
                case "minf":
                case "stbl":
                    moveChunks(data, box + 8, box + data.getInt(box), from, by);
                    break;
                case "stco":
                    for (int i = 0, count = data.getInt(box + 12); i < count; i++) {
                        int offset = data.getInt(box + 16 + i * 4);
                        if (offset >= from) {
                            data.putInt(box + 16 + i * 4, offset + by);
                        }
                    }
                    break;
                case "co64":
                    for (int i = 0, count = data.getInt(box + 12); i < count; i++) {
                        long offset = data.getLong(box + 16 + i * 8);
                        if (offset >= from) {
                            data.putLong(box + 16 + i * 8, offset + by);
                        }
                    }
                    break;
                default:
                    break;
            }
        }
    }

    private static String getName(ByteBuffer data, int box) {
        return new String(new char[]{(char) data.get(box + 4), (char) data.get(box + 5), (char) data.get(box + 6), (char) data.get(box + 7)});
    }

    private static int getBoxByName(ByteBuffer data, int start, int end, String boxName) {
        long size;
        for (long box = start; box < end; box += size) {
            if (getName(data, (int) box).equals(boxName)) return (int) box;
            size = data.getInt((int) box);
            if (size == 1) size = data.getLong((int) box + 8);
            if (size < 8) break;
        }
        return -1;
    }

}
