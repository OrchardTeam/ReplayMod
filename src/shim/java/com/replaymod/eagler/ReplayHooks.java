package com.replaymod.eagler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import com.replaymod.core.ReplayMod;
import com.replaymod.core.utils.Restrictions;
import com.replaymod.editor.ReplayModEditor;
import com.replaymod.extras.ReplayModExtras;
import com.replaymod.extras.playeroverview.PlayerOverview;
import com.replaymod.render.ReplayModRender;
import com.replaymod.simplepathing.ReplayModSimplePathing;
import com.replaymod.replay.gui.screen.GuiReplayViewer;
import com.replaymod.recording.ReplayModRecording;
import com.replaymod.recording.handler.RecordingEventHandler;
import com.replaymod.recording.packet.PacketListener;
import com.replaymod.replay.ReplayHandler;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.Setting;
import com.replaymod.replay.camera.CameraEntity;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;
import net.lax1dude.eaglercraft.v1_8.socket.EaglercraftNetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.lax1dude.eaglercraft.v1_8.netty.Unpooled;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import net.minecraft.network.play.server.S38PacketPlayerListItem;
import net.minecraft.stats.StatFileWriter;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

public class ReplayHooks {
    private static boolean started;
    private static String worldName = "world";

    private ReplayHooks() {
    }

    public static void start() {
        if (started) {
            return;
        }
        started = true;
        ReplayMod.instance.preInit();
        ReplayModRecording.instance.preInit();
        ReplayModReplay.instance.preInit();
        ReplayModRender.instance.preInit();
        ReplayModSimplePathing.instance.preInit();
        ReplayModExtras.instance.preInit();
        ReplayModEditor.instance.preInit();
        try {
            ReplayMod.instance.init();
            ReplayModRecording.instance.init();
            ReplayModReplay.instance.init();
            ReplayModExtras.instance.init();
            ReplayMod.instance.postInit();
            ReplayModReplay.instance.postInit();
            Minecraft.getMinecraft().gameSettings.loadOptions();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void setWorldName(String name) {
        worldName = name;
    }

    public static String worldName() {
        return worldName;
    }

    public static void openViewer() {
        new GuiReplayViewer(ReplayModReplay.instance).display();
    }

    public static boolean isReplay() {
        return ReplayModReplay.instance.getReplayHandler() != null;
    }

    public static boolean hidesHud() {
        return isReplay() && !ReplayMod.instance.getSettingsRegistry().get(Setting.SHOW_HUD);
    }

    public static boolean isHidden(Entity entity) {
        return isReplay() && entity instanceof EntityPlayer && ReplayModExtras.instance.get(PlayerOverview.class)
                .map(overview -> overview.isHidden(entity.getUniqueID())).orElse(false);
    }

    public static void afterWorld(float partialTicks) {
        if (isReplay()) {
            MinecraftForge.EVENT_BUS.post(new RenderWorldLastEvent(partialTicks));
        }
    }

    public static boolean isCamera() {
        return Minecraft.getMinecraft().thePlayer instanceof CameraEntity;
    }

    public static long time() {
        ReplayHandler handler = ReplayModReplay.instance.getReplayHandler();
        return handler != null ? handler.getReplaySender().currentTimeStamp() : Minecraft.getSystemTime();
    }

    public static EntityPlayerSP createCamera(Minecraft mc, World world, NetHandlerPlayClient handler, StatFileWriter stats) {
        return new CameraEntity(mc, world, handler, stats);
    }

    public static void connected(EaglercraftNetworkManager manager) {
        if (started) {
            ReplayModRecording.instance.initiateRecording(manager);
        }
    }

    static PacketListener listener() {
        return started ? ReplayModRecording.instance.getPacketListener() : null;
    }

    public static void joined(EaglercraftNetworkManager manager) {
        if (started && !isReplay()) {
            PacketBuffer data = new PacketBuffer(Unpooled.buffer());
            data.writeBytes(Restrictions.PLUGIN_CHANNEL.getBytes(StandardCharsets.UTF_8));
            manager.sendPacket(new C17PacketCustomPayload("REGISTER", data));
        }
    }

    public static void received(Packet<?> packet, byte[] data, int offset) {
        PacketListener listener = listener();
        if (listener != null) {
            listener.channelRead(packet, Arrays.copyOfRange(data, offset, data.length));
        }
    }

    public static void disconnected() {
        if (started) {
            FMLCommonHandler.instance().bus().post(new FMLNetworkEvent.ClientDisconnectionFromServerEvent());
        }
    }

    public static RecordingEventHandler recording() {
        return ReplayModRecording.instance.getEventHandler();
    }

    public static void playerList(S38PacketPlayerListItem packet, Map<EaglercraftUUID, NetworkPlayerInfo> known) {
        RecordingEventHandler handler = recording();
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (player != null && handler != null && packet.func_179768_b() == S38PacketPlayerListItem.Action.ADD_PLAYER) {
            for (S38PacketPlayerListItem.AddPlayerData data : packet.func_179767_a()) {
                if (data.getProfile() == null || data.getProfile().getId() == null) continue;
                // Only add spawn packet for our own player and only if he isn't known yet
                if (data.getProfile().getId().equals(player.getGameProfile().getId())
                        && !known.containsKey(data.getProfile().getId())) {
                    handler.onPlayerJoin();
                }
            }
        }
    }

    public static void respawned() {
        RecordingEventHandler handler = recording();
        if (handler != null) {
            handler.onPlayerRespawn();
        }
    }

    public static void blockBreak(int breaker, BlockPos pos, int progress) {
        RecordingEventHandler handler = recording();
        if (handler != null) {
            handler.onBlockBreakAnim(breaker, pos, progress);
        }
    }

    public static void clientTick(boolean start) {
        FMLCommonHandler.instance().bus().post(new TickEvent.ClientTickEvent(start ? TickEvent.Phase.START : TickEvent.Phase.END));
    }

    public static void renderTick(boolean start, float partialTicks) {
        FMLCommonHandler.instance().bus().post(new TickEvent.RenderTickEvent(start ? TickEvent.Phase.START : TickEvent.Phase.END, partialTicks));
    }

    public static void playerTick(EntityPlayer player) {
        FMLCommonHandler.instance().bus().post(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, player));
    }

    public static void keyInput() {
        FMLCommonHandler.instance().fireKeyInput();
    }

    public static boolean guiInit(GuiScreen gui, List<GuiButton> buttons, boolean before) {
        return MinecraftForge.EVENT_BUS.post(before ? new GuiScreenEvent.InitGuiEvent.Pre(gui, buttons) : new GuiScreenEvent.InitGuiEvent.Post(gui, buttons));
    }

    public static boolean guiAction(GuiScreen gui, GuiButton button, List<GuiButton> buttons) {
        return MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.ActionPerformedEvent.Pre(gui, button, buttons));
    }

    public static void guiDraw(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
        MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.DrawScreenEvent.Post(gui, mouseX, mouseY, partialTicks));
    }

    public static boolean guiMouse(GuiScreen gui) {
        return MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.MouseInputEvent.Pre(gui));
    }

    public static boolean guiKeyboard(GuiScreen gui) {
        return MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.KeyboardInputEvent.Pre(gui));
    }

    public static GuiScreen guiOpen(GuiScreen gui) {
        GuiOpenEvent event = new GuiOpenEvent(gui);
        MinecraftForge.EVENT_BUS.post(event);
        return event.gui;
    }

    public static boolean overlay(RenderGameOverlayEvent.ElementType type, float partialTicks, ScaledResolution resolution) {
        return MinecraftForge.EVENT_BUS.post(new RenderGameOverlayEvent.Pre(partialTicks, resolution, type));
    }

    public static boolean crosshair() {
        Minecraft mc = Minecraft.getMinecraft();
        return isCamera() && overlay(RenderGameOverlayEvent.ElementType.CROSSHAIRS, 0, mc.scaledResolution);
    }

    public static void overlayDone(float partialTicks, ScaledResolution resolution) {
        overlay(RenderGameOverlayEvent.ElementType.ALL, partialTicks, resolution);
        MinecraftForge.EVENT_BUS.post(new RenderGameOverlayEvent.Post(partialTicks, resolution, RenderGameOverlayEvent.ElementType.ALL));
    }

    public static boolean hand() {
        return MinecraftForge.EVENT_BUS.post(new RenderHandEvent());
    }

    public static float roll() {
        EntityViewRenderEvent.CameraSetup event = new EntityViewRenderEvent.CameraSetup();
        MinecraftForge.EVENT_BUS.post(event);
        return event.roll;
    }

    public static void eating(EntityPlayer player) {
        MinecraftForge.EVENT_BUS.post(new PlayerUseItemEvent.Start(player));
    }

    public static void sleeping(EntityPlayer player, BlockPos pos) {
        MinecraftForge.EVENT_BUS.post(new PlayerSleepInBedEvent(player, pos));
    }
}
