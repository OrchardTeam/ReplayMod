package net.minecraftforge.client.event;

import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.fml.common.eventhandler.Event;

public class RenderGameOverlayEvent extends Event {
    public enum ElementType {
        ALL, HELMET, PORTAL, CROSSHAIRS, BOSSHEALTH, ARMOR, HEALTH, FOOD, AIR, HOTBAR, EXPERIENCE, TEXT, HEALTHMOUNT, JUMPBAR, CHAT, PLAYER_LIST, DEBUG
    }

    public final float partialTicks;
    public final ScaledResolution resolution;
    public final ElementType type;

    public RenderGameOverlayEvent(float partialTicks, ScaledResolution resolution, ElementType type) {
        this.partialTicks = partialTicks;
        this.resolution = resolution;
        this.type = type;
    }

    public static class Pre extends RenderGameOverlayEvent {
        public Pre(float partialTicks, ScaledResolution resolution, ElementType type) {
            super(partialTicks, resolution, type);
        }
    }

    public static class Post extends RenderGameOverlayEvent {
        public Post(float partialTicks, ScaledResolution resolution, ElementType type) {
            super(partialTicks, resolution, type);
        }
    }
}
