package net.minecraftforge.common.config;

import org.json.JSONObject;

public class Property {
    private final JSONObject category;
    private final String key;
    private final Object initial;

    Property(JSONObject category, String key, Object initial) {
        this.category = category;
        this.key = key;
        this.initial = initial;
        if (!category.has(key)) {
            category.put(key, initial);
        }
    }

    public boolean getBoolean() {
        return category.optBoolean(key, (Boolean) initial);
    }

    public int getInt() {
        return category.optInt(key, (Integer) initial);
    }

    public double getDouble() {
        return category.optDouble(key, (Double) initial);
    }

    public String getString() {
        return category.optString(key, (String) initial);
    }

    public void set(Object value) {
        category.put(key, value);
    }
}
