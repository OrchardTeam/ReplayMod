package com.replaymod.render.hooks;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;

import java.util.ArrayList;

public class ChunkLoadingRenderGlobal {
    private static ChunkLoadingRenderGlobal hook;

    private final RenderGlobal hooked;
    private boolean passThrough;
    private int frame;

    public ChunkLoadingRenderGlobal(RenderGlobal renderGlobal) {
        this.hooked = renderGlobal;
        hook = this;
    }

    public static boolean isActive() {
        return hook != null;
    }

    public static boolean setupTerrain(Entity viewEntity, double partialTicks, ICamera camera, boolean playerSpectator) {
        if (hook == null || hook.passThrough) {
            return false;
        }
        hook.passThrough = true;
        do {
            hook.hooked.setupTerrain(viewEntity, partialTicks, camera, hook.nextFrameId(), playerSpectator);
            hook.loadChunks();
        } while (hook.hooked.displayListEntitiesDirty);
        hook.hooked.displayListEntitiesDirty = true;
        hook.passThrough = false;
        return true;
    }

    public static boolean updateChunks() {
        if (hook == null) {
            return false;
        }
        hook.loadChunks();
        return true;
    }

    private void loadChunks() {
        for (RenderChunk chunk : new ArrayList<>(hooked.chunksToUpdate)) {
            hooked.renderDispatcher.updateChunkNow(chunk);
            chunk.setNeedsUpdate(false);
            hooked.displayListEntitiesDirty = true;
        }
        hooked.chunksToUpdate.clear();
    }

    public void uninstall() {
        hook = null;
    }

    public int nextFrameId() {
        return frame++;
    }
}
