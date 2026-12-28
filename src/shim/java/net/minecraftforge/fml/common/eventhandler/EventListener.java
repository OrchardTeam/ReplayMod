package net.minecraftforge.fml.common.eventhandler;

public interface EventListener {
    void onEvent(Event event, EventPriority priority);
}
