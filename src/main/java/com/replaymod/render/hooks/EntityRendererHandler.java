package com.replaymod.render.hooks;

import com.replaymod.render.RenderSettings;
import com.replaymod.eagler.ReplayHooks;
import com.replaymod.render.capturer.CaptureData;
import com.replaymod.render.capturer.CubicOpenGlFrameCapturer;
import com.replaymod.render.capturer.StereoscopicOpenGlFrameCapturer;
import com.replaymod.render.capturer.WorldRenderer;
import lombok.Getter;
import com.replaymod.replay.camera.CameraEntity;
import net.minecraft.client.Minecraft;
import net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.entity.Entity;
import org.lwjgl.util.ReadableColor;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;

import java.io.IOException;

public class EntityRendererHandler implements WorldRenderer {
    public final Minecraft mc = Minecraft.getMinecraft();

    @Getter
    protected final RenderSettings settings;

    public CaptureData data;

    public boolean omnidirectional;

    public EntityRendererHandler(RenderSettings settings) {
        this.settings = settings;

        current = this;
    }

    @Override
    public void renderWorld(final float partialTicks, CaptureData data) {
        this.data = data;
        renderWorld(partialTicks, 0);
    }

    public void renderWorld(float partialTicks, long finishTimeNano) {
        ReplayHooks.renderTick(true, partialTicks);
        mc.entityRenderer.renderWorld(partialTicks, finishTimeNano);
        ReplayHooks.renderTick(false, partialTicks);
    }

    @Override
    public void close() throws IOException {
        current = null;
    }

    @Override
    public void setOmnidirectional(boolean omnidirectional) {
        this.omnidirectional = omnidirectional;
    }

    public static EntityRendererHandler current;

    public static boolean isExporting() {
        return current != null;
    }

    public static boolean isOmnidirectional() {
        return current != null && current.omnidirectional;
    }

    public static float fov(float fov) {
        return isOmnidirectional() ? 90 : fov;
    }

    public static float aspect(float aspect) {
        return isOmnidirectional() ? 1 : aspect;
    }

    public static float eye(float distance) {
        return current == null ? 0 : current.data == StereoscopicOpenGlFrameCapturer.Data.LEFT_EYE ? distance
                : current.data == StereoscopicOpenGlFrameCapturer.Data.RIGHT_EYE ? -distance : 0;
    }

    public static boolean hideNames() {
        return current != null && !current.settings.isRenderNameTags();
    }

    public static ReadableColor chromaKey() {
        return current == null ? null : current.settings.getChromaKeyingColor();
    }

    public static void clearChromaKey() {
        ReadableColor color = chromaKey();
        GlStateManager.clearColor(color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f, 1);
        GlStateManager.clear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT);
    }

    public static void renderParticle(EntityFX fx, net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer worldRenderer, Entity view, float partialTicks,
                                      float rotX, float rotXZ, float rotZ, float rotYZ, float rotXY) {
        if (isOmnidirectional()) {
            // Align all particles towards the camera
            double dx = fx.prevPosX + (fx.posX - fx.prevPosX) * partialTicks - view.posX;
            double dy = fx.prevPosY + (fx.posY - fx.prevPosY) * partialTicks - view.posY;
            double dz = fx.prevPosZ + (fx.posZ - fx.prevPosZ) * partialTicks - view.posZ;
            double pitch = -Math.atan2(dy, Math.sqrt(dx * dx + dz * dz));
            double yaw = -Math.atan2(dx, dz);

            rotX = (float) Math.cos(yaw);
            rotZ = (float) Math.sin(yaw);
            rotXZ = (float) Math.cos(pitch);

            rotYZ = (float) (-rotZ * Math.sin(pitch));
            rotXY = (float) (rotX * Math.sin(pitch));
        }
        fx.renderParticle(worldRenderer, view, partialTicks, rotX, rotXZ, rotZ, rotYZ, rotXY);
    }

    private static float[] rotation;

    public static void beforeCamera() {
        if (current == null) {
            return;
        }
        Entity entity = current.mc.getRenderViewEntity();
        CameraEntity camera = entity instanceof CameraEntity ? (CameraEntity) entity : null;
        rotation = new float[]{entity.rotationYaw, entity.rotationPitch, entity.prevRotationYaw, entity.prevRotationPitch, camera == null ? 0 : camera.roll};
        if (current.settings.isStabilizeYaw()) {
            entity.prevRotationYaw = entity.rotationYaw = 0;
        }
        if (current.settings.isStabilizePitch()) {
            entity.prevRotationPitch = entity.rotationPitch = 0;
        }
        if (current.settings.isStabilizeRoll() && camera != null) {
            camera.roll = 0;
        }
        if (current.data instanceof CubicOpenGlFrameCapturer.Data) {
            switch ((CubicOpenGlFrameCapturer.Data) current.data) {
                case FRONT:
                    break;
                case RIGHT:
                    GlStateManager.rotate(90, 0.0F, 1.0F, 0.0F);
                    break;
                case BACK:
                    GlStateManager.rotate(180, 0.0F, 1.0F, 0.0F);
                    break;
                case LEFT:
                    GlStateManager.rotate(-90, 0.0F, 1.0F, 0.0F);
                    break;
                case BOTTOM:
                    GlStateManager.rotate(90, 1.0F, 0.0F, 0.0F);
                    break;
                case TOP:
                    GlStateManager.rotate(-90, 1.0F, 0.0F, 0.0F);
                    break;
            }
        }
        if (current.omnidirectional) {
            // Minecraft goes back a little so we have to revert that
            GlStateManager.translate(0.0F, 0.0F, 0.1F);
        }
    }

    public static void afterCamera() {
        if (current == null || rotation == null) {
            return;
        }
        Entity entity = current.mc.getRenderViewEntity();
        entity.rotationYaw = rotation[0];
        entity.rotationPitch = rotation[1];
        entity.prevRotationYaw = rotation[2];
        entity.prevRotationPitch = rotation[3];
        if (entity instanceof CameraEntity) {
            ((CameraEntity) entity).roll = rotation[4];
        }
        rotation = null;
    }
}
