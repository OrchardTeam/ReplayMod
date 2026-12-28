package com.google.gson.stream;

import com.google.common.io.CharStreams;
import java.io.Closeable;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class JsonReader implements Closeable {
    private final List<JsonToken> tokens = new ArrayList<>();
    private final List<Object> values = new ArrayList<>();
    private int position;

    public JsonReader(Reader in) throws IOException {
        String text = CharStreams.toString(in).trim();
        add(text.startsWith("[") ? new JSONArray(text) : new JSONObject(text));
        add(JsonToken.END_DOCUMENT, null);
    }

    private void add(JsonToken token, Object value) {
        tokens.add(token);
        values.add(value);
    }

    private void add(Object value) {
        if (value instanceof JSONObject) {
            add(JsonToken.BEGIN_OBJECT, null);
            JSONObject object = (JSONObject) value;
            for (String key : object.keySet()) {
                add(JsonToken.NAME, key);
                add(object.get(key));
            }
            add(JsonToken.END_OBJECT, null);
        } else if (value instanceof JSONArray) {
            add(JsonToken.BEGIN_ARRAY, null);
            for (Object each : (JSONArray) value) {
                add(each);
            }
            add(JsonToken.END_ARRAY, null);
        } else if (value == null || value == JSONObject.NULL) {
            add(JsonToken.NULL, null);
        } else {
            add(value instanceof Number ? JsonToken.NUMBER : value instanceof Boolean ? JsonToken.BOOLEAN : JsonToken.STRING, value);
        }
    }

    private Object next(JsonToken token) throws IOException {
        if (tokens.get(position) != token) {
            throw new IOException("Expected " + token + " but was " + tokens.get(position));
        }
        return values.get(position++);
    }

    public JsonToken peek() {
        return tokens.get(position);
    }

    public boolean hasNext() {
        return peek() != JsonToken.END_ARRAY && peek() != JsonToken.END_OBJECT;
    }

    public void beginArray() throws IOException {
        next(JsonToken.BEGIN_ARRAY);
    }

    public void endArray() throws IOException {
        next(JsonToken.END_ARRAY);
    }

    public void beginObject() throws IOException {
        next(JsonToken.BEGIN_OBJECT);
    }

    public void endObject() throws IOException {
        next(JsonToken.END_OBJECT);
    }

    public String nextName() throws IOException {
        return (String) next(JsonToken.NAME);
    }

    public String nextString() throws IOException {
        return peek() == JsonToken.NUMBER ? next(JsonToken.NUMBER).toString() : (String) next(JsonToken.STRING);
    }

    public boolean nextBoolean() throws IOException {
        return (Boolean) next(JsonToken.BOOLEAN);
    }

    public void nextNull() throws IOException {
        next(JsonToken.NULL);
    }

    public int nextInt() throws IOException {
        return ((Number) next(JsonToken.NUMBER)).intValue();
    }

    public long nextLong() throws IOException {
        return ((Number) next(JsonToken.NUMBER)).longValue();
    }

    public double nextDouble() throws IOException {
        return ((Number) next(JsonToken.NUMBER)).doubleValue();
    }

    @Override
    public void close() {
    }
}
