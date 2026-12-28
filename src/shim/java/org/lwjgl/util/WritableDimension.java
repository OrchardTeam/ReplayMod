package org.lwjgl.util;

public interface WritableDimension {
    void setSize(int w, int h);

    void setSize(ReadableDimension d);

    void setWidth(int width);

    void setHeight(int height);
}
