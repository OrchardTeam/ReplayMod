package net.minecraftforge.fml.client.registry;

import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

public class ClientRegistry {
    public static void registerKeyBinding(KeyBinding key) {
        GameSettings settings = Minecraft.getMinecraft().gameSettings;
        KeyBinding[] keys = Arrays.copyOf(settings.keyBindings, settings.keyBindings.length + 1);
        keys[keys.length - 1] = key;
        settings.keyBindings = keys;
    }
}
