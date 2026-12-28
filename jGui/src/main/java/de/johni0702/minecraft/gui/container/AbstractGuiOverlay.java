/*
 * This file is part of jGui API, licensed under the MIT License (MIT).
 *
 * Copyright (c) 2016 johni0702 <https://github.com/johni0702>
 * Copyright (c) contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package de.johni0702.minecraft.gui.container;

import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.EventListener;
import net.minecraftforge.fml.common.eventhandler.Event;
import de.johni0702.minecraft.gui.GuiRenderer;
import de.johni0702.minecraft.gui.MinecraftGuiRenderer;
import de.johni0702.minecraft.gui.OffsetGuiRenderer;
import de.johni0702.minecraft.gui.RenderInfo;
import de.johni0702.minecraft.gui.element.GuiElement;
import de.johni0702.minecraft.gui.function.*;
import de.johni0702.minecraft.gui.utils.MouseUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.util.ReportedException;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.lax1dude.eaglercraft.v1_8.Mouse;
import org.lwjgl.util.Dimension;
import org.lwjgl.util.Point;
import org.lwjgl.util.ReadableDimension;
import org.lwjgl.util.ReadablePoint;

import java.io.IOException;
import java.util.concurrent.Callable;

public abstract class AbstractGuiOverlay<T extends AbstractGuiOverlay<T>> extends AbstractGuiContainer<T> {

    private final UserInputGuiScreen userInputGuiScreen = new UserInputGuiScreen();
    private final EventHandler eventHandler = new EventHandler();
    private boolean visible;
    private Dimension screenSize;
    private boolean mouseVisible;
    private boolean closeable = true;

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        if (this.visible != visible) {
            if (visible) {
                forEach(Loadable.class, each -> each.load());
                MinecraftForge.EVENT_BUS.register(eventHandler);
            } else {
                forEach(Closeable.class, each -> each.close());
                MinecraftForge.EVENT_BUS.unregister(eventHandler);
            }
            updateUserInputGui();
        }
        this.visible = visible;
    }

    public boolean isMouseVisible() {
        return mouseVisible;
    }

    public void setMouseVisible(boolean mouseVisible) {
        this.mouseVisible = mouseVisible;
        updateUserInputGui();
    }

    public boolean isCloseable() {
        return closeable;
    }

    public void setCloseable(boolean closeable) {
        this.closeable = closeable;
    }

    /**
     * @see #setAllowUserInput(boolean)
     */
    public boolean isAllowUserInput() {
        return userInputGuiScreen.allowUserInput;
    }

    /**
     * Enable/Disable user input for this overlay while the mouse is visible.
     * User input are things like moving the player, attacking/interacting, key bindings but not input into the
     * GUI elements such as text fields.
     * Default for overlays is {@code true} whereas for normal GUI screens it is {@code false}.
     * @param allowUserInput {@code true} to allow user input, {@code false} to disallow it
     * @see net.minecraft.client.gui.GuiScreen#allowUserInput
     */
    public void setAllowUserInput(boolean allowUserInput) {
        userInputGuiScreen.allowUserInput = allowUserInput;
    }

    private void updateUserInputGui() {
        Minecraft mc = getMinecraft();
        if (visible) {
            if (mouseVisible) {
                if (mc.currentScreen != userInputGuiScreen) {
                    mc.displayGuiScreen(userInputGuiScreen);
                }
            } else {
                if (mc.currentScreen == userInputGuiScreen) {
                    mc.displayGuiScreen(null);
                }
            }
        }
    }

    @Override
    public void draw(GuiRenderer renderer, ReadableDimension size, RenderInfo renderInfo) {
        super.draw(renderer, size, renderInfo);
        if (mouseVisible && renderInfo.layer == getMaxLayer()) {
            final GuiElement tooltip = forEachFirst(GuiElement.class, each -> each.getTooltip(renderInfo));
            if (tooltip != null) {
                final ReadableDimension tooltipSize = tooltip.getMinSize();
                int x, y;
                if (renderInfo.mouseX + 8 + tooltipSize.getWidth() < screenSize.getWidth()) {
                    x = renderInfo.mouseX + 8;
                } else {
                    x = screenSize.getWidth() - tooltipSize.getWidth() - 1;
                }
                if (renderInfo.mouseY + 8 + tooltipSize.getHeight() < screenSize.getHeight()) {
                    y = renderInfo.mouseY + 8;
                } else {
                    y = screenSize.getHeight() - tooltipSize.getHeight() - 1;
                }
                final ReadablePoint position = new Point(x, y);
                try {
                    OffsetGuiRenderer eRenderer = new OffsetGuiRenderer(renderer, position, tooltipSize);
                    tooltip.draw(eRenderer, tooltipSize, renderInfo);
                } catch (Exception ex) {
                    CrashReport crashReport = CrashReport.makeCrashReport(ex, "Rendering Gui Tooltip");
                    renderInfo.addTo(crashReport);
                    CrashReportCategory category = crashReport.makeCategory("Gui container details");
                    category.addCrashSectionCallable("Container", new Callable() {
                        @Override
                        public Object call() throws Exception {
                            return this;
                        }
                    });
                    category.addCrashSection("Width", size.getWidth());
                    category.addCrashSection("Height", size.getHeight());
                    category = crashReport.makeCategory("Tooltip details");
                    category.addCrashSectionCallable("Element", new Callable() {
                        @Override
                        public Object call() throws Exception {
                            return tooltip;
                        }
                    });
                    category.addCrashSectionCallable("Position", new Callable() {
                        @Override
                        public Object call() throws Exception {
                            return position;
                        }
                    });
                    category.addCrashSectionCallable("Size", new Callable() {
                        @Override
                        public Object call() throws Exception {
                            return tooltipSize;
                        }
                    });
                    throw new ReportedException(crashReport);
                }
            }
        }
    }

    @Override
    public ReadableDimension getMinSize() {
        return screenSize;
    }

    @Override
    public ReadableDimension getMaxSize() {
        return screenSize;
    }

    private class EventHandler implements EventListener {
        private MinecraftGuiRenderer renderer;

        public void renderOverlay(RenderGameOverlayEvent.Post event) {
            if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
                updateRenderer();
                int layers = getMaxLayer();
                int mouseX = -1, mouseY = -1;
                if (mouseVisible) {
                    Point mouse = MouseUtils.getMousePos();
                    mouseX = mouse.getX();
                    mouseY = mouse.getY();
                }
                for (int layer = 0; layer <= layers; layer++) {
                    draw(renderer, screenSize, new RenderInfo(event.partialTicks, mouseX, mouseY, layer));
                }
            }
        }

        public void tickOverlay(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.START) {
                forEach(Tickable.class, each -> each.tick());
            }
        }

        private void updateRenderer() {
            Minecraft mc = getMinecraft();
            ScaledResolution res = new ScaledResolution(mc);
            if (screenSize == null
                    || screenSize.getWidth() != res.getScaledWidth()
                    || screenSize.getHeight() != res.getScaledHeight()) {
                screenSize = new Dimension(res.getScaledWidth(), res.getScaledHeight());
                renderer = new MinecraftGuiRenderer(res);
            }
        }

        @Override
        public void onEvent(Event event, EventPriority priority) {
            if (event instanceof RenderGameOverlayEvent.Post && priority == EventPriority.NORMAL) {
                renderOverlay((RenderGameOverlayEvent.Post) event);
            }
            if (event instanceof TickEvent.ClientTickEvent && priority == EventPriority.NORMAL) {
                tickOverlay((TickEvent.ClientTickEvent) event);
            }
        }
    }

    protected class UserInputGuiScreen extends net.minecraft.client.gui.GuiScreen {

        {
            allowUserInput = true;
        }

        @Override
        protected void keyTyped(char typedChar, int keyCode) {
            forEachHandled(Typeable.class, each -> each.typeKey(MouseUtils.getMousePos(), keyCode, typedChar, isCtrlKeyDown(), isShiftKeyDown()));
            if (closeable) {
                super.keyTyped(typedChar, keyCode);
            }
        }

        @Override
        protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
            forEachHandled(Clickable.class, each -> each.mouseClick(new Point(mouseX, mouseY), mouseButton));
        }

        @Override
        protected void mouseReleased(int mouseX, int mouseY, int mouseButton) {
            forEachHandled(Draggable.class, each -> each.mouseRelease(new Point(mouseX, mouseY), mouseButton));
        }

        @Override
        protected void mouseClickMove(int mouseX, int mouseY, int mouseButton, long timeSinceLastClick) {
            forEachHandled(Draggable.class, each -> each.mouseDrag(new Point(mouseX, mouseY), mouseButton, timeSinceLastClick));
        }

        @Override
        public void updateScreen() {
            forEach(Tickable.class, each -> each.tick());
        }

        @Override
        public void handleMouseInput() throws IOException {
            int wheel = Mouse.getEventDWheel();
            super.handleMouseInput();
            if (wheel != 0) {
                forEachHandled(Scrollable.class, each -> each.scroll(MouseUtils.getMousePos(), wheel));
            }
        }

        @Override
        public void onGuiClosed() {
            mouseVisible = false;
        }

        public AbstractGuiOverlay<T> getOverlay() {
            return AbstractGuiOverlay.this;
        }
    }
}
