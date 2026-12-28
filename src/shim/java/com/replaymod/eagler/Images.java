package com.replaymod.eagler;

import com.google.common.io.ByteStreams;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

public class Images {
    public static ImageData read(InputStream in) throws IOException {
        byte[] data = ByteStreams.toByteArray(in);
        ImageData image = ImageData.loadImageFile(data, data.length > 1 && data[0] == (byte) 0xFF ? "image/jpeg" : "image/png");
        if (image == null) {
            throw new IOException("Not an image");
        }
        return image;
    }

    public static void write(ImageData image, OutputStream out) throws IOException {
        DataOutputStream png = new DataOutputStream(out);
        png.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream header = new DataOutputStream(bytes);
        header.writeInt(image.width);
        header.writeInt(image.height);
        header.write(new byte[]{8, 2, 0, 0, 0});
        chunk(png, "IHDR", bytes.toByteArray());

        bytes = new ByteArrayOutputStream();
        try (DeflaterOutputStream pixels = new DeflaterOutputStream(bytes)) {
            byte[] row = new byte[image.width * 3 + 1];
            for (int y = 0; y < image.height; y++) {
                for (int x = 0; x < image.width; x++) {
                    int color = image.pixels[y * image.width + x];
                    row[x * 3 + 1] = (byte) color;
                    row[x * 3 + 2] = (byte) (color >> 8);
                    row[x * 3 + 3] = (byte) (color >> 16);
                }
                pixels.write(row);
            }
        }
        chunk(png, "IDAT", bytes.toByteArray());
        chunk(png, "IEND", new byte[0]);
        png.flush();
    }

    private static void chunk(DataOutputStream out, String name, byte[] data) throws IOException {
        byte[] type = name.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(type);
        crc.update(data);
        out.writeInt(data.length);
        out.write(type);
        out.write(data);
        out.writeInt((int) crc.getValue());
    }
}
