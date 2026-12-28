package com.replaymod.eagler;

import net.lax1dude.eaglercraft.v1_8.Mouse;
import net.lax1dude.eaglercraft.v1_8.internal.EnumCursorType;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

public class VanillaButton extends GuiButton {
    private static final int TEXTURE_Y = 46;
    private static final int TEXTURE_WIDTH = 200;
    private static final int NORMAL = 0xE0E0E0;
    private static final int HOVERED = 0xFFFFA0;
    private static final int DISABLED = 0xA0A0A0;

    public VanillaButton(int id, int x, int y, int width, int height, String text) {
        super(id, x, y, width, height, text);
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) {
            return;
        }
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height;
        if (enabled && hovered) {
            Mouse.showCursor(EnumCursorType.HAND);
        }
        mc.getTextureManager().bindTexture(buttonTextures);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        int textureY = TEXTURE_Y + getHoverState(hovered) * 20;
        int half = width / 2;
        drawTexturedModalRect(xPosition, yPosition, 0, textureY, half, height);
        drawTexturedModalRect(xPosition + half, yPosition, TEXTURE_WIDTH - (width - half), textureY, width - half, height);
        int color = !enabled ? DISABLED : hovered ? HOVERED : NORMAL;
        drawCenteredString(mc.fontRendererObj, displayString, xPosition + half, yPosition + (height - 8) / 2, color);
    }
}
