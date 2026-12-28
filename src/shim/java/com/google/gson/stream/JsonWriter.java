package com.google.gson.stream;

import java.io.Closeable;
import java.io.IOException;
import java.io.Writer;
import org.json.JSONObject;

public class JsonWriter implements Closeable {
    private final Writer out;
    private boolean first = true;
    private boolean named;

    public JsonWriter(Writer out) {
        this.out = out;
    }

    private JsonWriter put(String text) throws IOException {
        if (!first && !named) {
            out.write(',');
        }
        out.write(text);
        first = false;
        named = false;
        return this;
    }

    private JsonWriter begin(String text) throws IOException {
        put(text);
        first = true;
        return this;
    }

    private JsonWriter end(char text) throws IOException {
        out.write(text);
        first = false;
        return this;
    }

    public JsonWriter beginArray() throws IOException {
        return begin("[");
    }

    public JsonWriter endArray() throws IOException {
        return end(']');
    }

    public JsonWriter beginObject() throws IOException {
        return begin("{");
    }

    public JsonWriter endObject() throws IOException {
        return end('}');
    }

    public JsonWriter name(String name) throws IOException {
        put(JSONObject.quote(name));
        out.write(':');
        named = true;
        return this;
    }

    public JsonWriter value(String value) throws IOException {
        return value == null ? nullValue() : put(JSONObject.quote(value));
    }

    public JsonWriter value(boolean value) throws IOException {
        return put(Boolean.toString(value));
    }

    public JsonWriter value(long value) throws IOException {
        return put(Long.toString(value));
    }

    public JsonWriter value(double value) throws IOException {
        return put(Double.toString(value));
    }

    public JsonWriter value(Number value) throws IOException {
        return value == null ? nullValue() : put(value.toString());
    }

    public JsonWriter nullValue() throws IOException {
        return put("null");
    }

    public void flush() throws IOException {
        out.flush();
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
