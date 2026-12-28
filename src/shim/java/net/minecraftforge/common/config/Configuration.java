package net.minecraftforge.common.config;

import java.nio.charset.StandardCharsets;
import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import org.json.JSONException;
import org.json.JSONObject;

public class Configuration {
    private final String name;
    private JSONObject data = new JSONObject();

    public Configuration(String name) {
        this.name = name;
    }

    public void load() {
        byte[] stored = EagRuntime.getStorage(name);
        if (stored != null) {
            try {
                data = new JSONObject(new String(stored, StandardCharsets.UTF_8));
            } catch (JSONException e) {
                data = new JSONObject();
            }
        }
    }

    public void save() {
        EagRuntime.setStorage(name, data.toString().getBytes(StandardCharsets.UTF_8));
    }

    public Property get(String category, String key, Object initial) {
        JSONObject found = data.optJSONObject(category);
        if (found == null) {
            data.put(category, found = new JSONObject());
        }
        return new Property(found, key, initial);
    }
}
