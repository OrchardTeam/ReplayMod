package org.lwjgl.util;

public class Point implements ReadablePoint, WritablePoint {
    private int x;
    private int y;

    public Point() {
    }

    public Point(int x, int y) {
        setLocation(x, y);
    }

    public Point(ReadablePoint p) {
        setLocation(p);
    }

    @Override
    public void setLocation(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public void setLocation(ReadablePoint p) {
        setLocation(p.getX(), p.getY());
    }

    @Override
    public void setX(int x) {
        this.x = x;
    }

    @Override
    public void setY(int y) {
        this.y = y;
    }

    public void translate(int dx, int dy) {
        x += dx;
        y += dy;
    }

    public void translate(ReadablePoint p) {
        translate(p.getX(), p.getY());
    }

    public void untranslate(ReadablePoint p) {
        translate(-p.getX(), -p.getY());
    }

    @Override
    public int getX() {
        return x;
    }

    @Override
    public int getY() {
        return y;
    }

    @Override
    public void getLocation(WritablePoint dest) {
        dest.setLocation(x, y);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Point && ((Point) o).x == x && ((Point) o).y == y;
    }

    @Override
    public int hashCode() {
        return x * 31 + y;
    }
}
