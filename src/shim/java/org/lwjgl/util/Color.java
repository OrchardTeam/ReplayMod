package org.lwjgl.util;

public class Color implements ReadableColor {
    private int red;
    private int green;
    private int blue;
    private int alpha;

    public Color() {
        this(0, 0, 0, 255);
    }

    public Color(int r, int g, int b) {
        this(r, g, b, 255);
    }

    public Color(int r, int g, int b, int a) {
        set(r, g, b, a);
    }

    public Color(ReadableColor c) {
        setColor(c);
    }

    public void set(int r, int g, int b, int a) {
        red = r & 255;
        green = g & 255;
        blue = b & 255;
        alpha = a & 255;
    }

    public void set(int r, int g, int b) {
        set(r, g, b, 255);
    }

    public void setColor(ReadableColor c) {
        set(c.getRed(), c.getGreen(), c.getBlue(), c.getAlpha());
    }

    public void fromHSB(float hue, float saturation, float brightness) {
        float h = (hue - (float) Math.floor(hue)) * 6;
        float f = h - (float) Math.floor(h);
        float p = brightness * (1 - saturation);
        float q = brightness * (1 - saturation * f);
        float t = brightness * (1 - saturation * (1 - f));
        float[][] all = {{brightness, t, p}, {q, brightness, p}, {p, brightness, t}, {p, q, brightness}, {t, p, brightness}, {brightness, p, q}};
        float[] c = all[(int) h % 6];
        set((int) (c[0] * 255 + 0.5f), (int) (c[1] * 255 + 0.5f), (int) (c[2] * 255 + 0.5f));
    }

    public float[] toHSB(float[] dest) {
        float[] out = dest == null ? new float[3] : dest;
        int max = Math.max(red, Math.max(green, blue));
        int min = Math.min(red, Math.min(green, blue));
        float range = max - min;
        float hue = 0;
        if (range != 0) {
            hue = max == red ? (green - blue) / range : max == green ? 2 + (blue - red) / range : 4 + (red - green) / range;
            hue = (hue < 0 ? hue + 6 : hue) / 6;
        }
        out[0] = hue;
        out[1] = max == 0 ? 0 : range / max;
        out[2] = max / 255f;
        return out;
    }

    @Override
    public int getRed() {
        return red;
    }

    @Override
    public int getGreen() {
        return green;
    }

    @Override
    public int getBlue() {
        return blue;
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ReadableColor)) {
            return false;
        }
        ReadableColor c = (ReadableColor) o;
        return c.getRed() == red && c.getGreen() == green && c.getBlue() == blue && c.getAlpha() == alpha;
    }

    @Override
    public int hashCode() {
        return red << 24 | green << 16 | blue << 8 | alpha;
    }
}
