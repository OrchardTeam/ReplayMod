package com.replaymod.extras.playeroverview;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import com.google.common.base.Optional;
import com.google.common.base.Predicate;
import com.replaymod.core.ReplayMod;
import com.replaymod.core.utils.Utils;
import com.replaymod.extras.Extra;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.camera.CameraEntity;
import com.replaymod.replay.events.ReplayCloseEvent;
import com.replaymod.replay.events.ReplayOpenEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.lax1dude.eaglercraft.v1_8.Keyboard;
import net.lax1dude.eaglercraft.v1_8.internal.KeyboardConstants;

import java.io.IOException;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;
import java.util.*;

public class PlayerOverview implements Extra, EventListener {
    private ReplayModReplay module;

    private final Set<EaglercraftUUID> hiddenPlayers = new HashSet<>();
    private boolean savingEnabled;

    @Override
    public void register(final ReplayMod mod) throws Exception {
        this.module = ReplayModReplay.instance;

        mod.getKeyBindingRegistry().registerKeyBinding("replaymod.input.playeroverview", KeyboardConstants.KEY_B, new Runnable() {
            @Override
            public void run() {
                if (module.getReplayHandler() != null) {
                    @SuppressWarnings("unchecked")
                    List<EntityPlayer> players = mod.getMinecraft().theWorld.getPlayers(EntityPlayer.class, new Predicate() {
                        @Override
                        public boolean apply(Object input) {
                            return !(input instanceof CameraEntity); // Exclude the camera entity
                        }
                    });
                    if (!Utils.isCtrlDown()) {
                        // Hide all players that have an EaglercraftUUID v2 (commonly used for NPCs)
                        Iterator<EntityPlayer> iter = players.iterator();
                        while (iter.hasNext()) {
                            EaglercraftUUID uuid = iter.next().getGameProfile().getId();
                            if (uuid != null && (uuid.msb >> 12 & 15) == 2) {
                                iter.remove();
                            }
                        }
                    }
                    new PlayerOverviewGui(PlayerOverview.this, players).display();
                }
            }
        });

        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    public boolean isHidden(EaglercraftUUID uuid) {
        return hiddenPlayers.contains(uuid);
    }

    public void setHidden(EaglercraftUUID uuid, boolean hidden) {
        if (hidden) {
            hiddenPlayers.add(uuid);
        } else {
            hiddenPlayers.remove(uuid);
        }
    }

    public void onReplayOpen(ReplayOpenEvent.Pre event) throws IOException {
        Optional<Set<EaglercraftUUID>> savedData = event.getReplayHandler().getReplayFile().getInvisiblePlayers();
        if (savedData.isPresent()) {
            hiddenPlayers.addAll(savedData.get());
            savingEnabled = true;
        } else {
            savingEnabled = false;
        }
    }

    public void onReplayClose(ReplayCloseEvent.Pre event) throws IOException {
        hiddenPlayers.clear();
    }

    public void oRenderHand(RenderHandEvent event) {
        Entity view = module.getCore().getMinecraft().getRenderViewEntity();
        if (view != null && isHidden(view.getUniqueID())) {
            event.setCanceled(true);
        }
    }

    public boolean isSavingEnabled() {
        return savingEnabled;
    }

    public void setSavingEnabled(boolean savingEnabled) {
        this.savingEnabled = savingEnabled;
    }

    public void saveHiddenPlayers() {
        if (savingEnabled) {
            try {
                module.getReplayHandler().getReplayFile().writeInvisiblePlayers(hiddenPlayers);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    public void onEvent(Event event, EventPriority priority) {
        if (event instanceof ReplayOpenEvent.Pre && priority == EventPriority.NORMAL) {
            try {
                onReplayOpen((ReplayOpenEvent.Pre) event);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        if (event instanceof ReplayCloseEvent.Pre && priority == EventPriority.NORMAL) {
            try {
                onReplayClose((ReplayCloseEvent.Pre) event);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        if (event instanceof RenderHandEvent && priority == EventPriority.NORMAL) {
            oRenderHand((RenderHandEvent) event);
        }
    }
}
