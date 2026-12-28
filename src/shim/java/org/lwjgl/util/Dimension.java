package org.lwjgl.util;

public class Dimension implements ReadableDimension, WritableDimension {
    private int width;
    private int height;

    public Dimension() {
    }

    public Dimension(int w, int h) {
        setSize(w, h);
    }

    public Dimension(ReadableDimension d) {
        setSize(d);
    }

    @Override
    public void setSize(int w, int h) {
        width = w;
        height = h;
    }

    @Override
    public void setSize(ReadableDimension d) {
        setSize(d.getWidth(), d.getHeight());
    }

    @Override
    public void setWidth(int width) {
        this.width = width;
    }

    @Override
    public void setHeight(int height) {
        this.height = height;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void getSize(WritableDimension dest) {
        dest.setSize(width, height);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ReadableDimension && ((ReadableDimension) o).getWidth() == width && ((ReadableDimension) o).getHeight() == height;
    }

    @Override
    public int hashCode() {
        return width * 31 + height;
    }
}
