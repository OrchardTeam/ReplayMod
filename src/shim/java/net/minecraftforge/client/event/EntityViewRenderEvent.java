package net.minecraftforge.client.event;

import net.minecraftforge.fml.common.eventhandler.Event;

public class EntityViewRenderEvent extends Event {
    public static class CameraSetup extends EntityViewRenderEvent {
        public float roll;
    }
}
