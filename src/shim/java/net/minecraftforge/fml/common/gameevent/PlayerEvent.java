package net.minecraftforge.fml.common.gameevent;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.eventhandler.Event;

public class PlayerEvent extends Event {
    public final EntityPlayer player;

    public PlayerEvent(EntityPlayer player) {
        this.player = player;
    }

    public static class ItemPickupEvent extends PlayerEvent {
        public final EntityItem pickedUp;

        public ItemPickupEvent(EntityPlayer player, EntityItem pickedUp) {
            super(player);
            this.pickedUp = pickedUp;
        }
    }
}
