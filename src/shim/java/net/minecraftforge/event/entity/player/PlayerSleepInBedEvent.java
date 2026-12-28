package net.minecraftforge.event.entity.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraftforge.fml.common.eventhandler.Event;

public class PlayerSleepInBedEvent extends Event {
    public final EntityPlayer entityPlayer;
    public final BlockPos pos;

    public PlayerSleepInBedEvent(EntityPlayer player, BlockPos pos) {
        this.entityPlayer = player;
        this.pos = pos;
    }
}
