package net.minecraftforge.fml.common.eventhandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class EventBus {
    private static final EventPriority[] PRIORITIES = EventPriority.values();

    private EventListener[] listeners = {};

    public void register(EventListener listener) {
        List<EventListener> list = new ArrayList<>(Arrays.asList(listeners));
        if (!list.contains(listener)) {
            list.add(listener);
            listeners = list.toArray(new EventListener[0]);
        }
    }

    public void unregister(EventListener listener) {
        List<EventListener> list = new ArrayList<>(Arrays.asList(listeners));
        if (list.remove(listener)) {
            listeners = list.toArray(new EventListener[0]);
        }
    }

    public boolean post(Event event) {
        EventListener[] all = listeners;
        for (EventPriority priority : PRIORITIES) {
            for (EventListener listener : all) {
                listener.onEvent(event, priority);
            }
        }
        return event.isCanceled();
    }
}
