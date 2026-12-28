package net.minecraftforge.fml.common;

import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.gameevent.InputEvent;

public class FMLCommonHandler {
    private static final FMLCommonHandler INSTANCE = new FMLCommonHandler();

    private final EventBus bus = new EventBus();

    public static FMLCommonHandler instance() {
        return INSTANCE;
    }

    public EventBus bus() {
        return bus;
    }

    public void fireKeyInput() {
        bus.post(new InputEvent.KeyInputEvent());
    }

    public void fireMouseInput() {
        bus.post(new InputEvent.MouseInputEvent());
    }
}
