package net.minecraftforge.event.entity.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.eventhandler.Event;

public class PlayerUseItemEvent extends Event {
    public final EntityPlayer entityPlayer;

    public PlayerUseItemEvent(EntityPlayer player) {
        this.entityPlayer = player;
    }

    public static class Start extends PlayerUseItemEvent {
        public Start(EntityPlayer player) {
            super(player);
        }
    }
}
