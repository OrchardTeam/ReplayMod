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
package de.johni0702.minecraft.gui.element;

import com.google.common.base.Function;
import com.google.common.collect.Iterables;
import com.google.common.collect.Ordering;
import de.johni0702.minecraft.gui.container.GuiContainer;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.util.ReportedException;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

public abstract class AbstractComposedGuiElement<T extends AbstractComposedGuiElement<T>>
        extends AbstractGuiElement<T> implements ComposedGuiElement<T> {
    public AbstractComposedGuiElement() {
    }

    public AbstractComposedGuiElement(GuiContainer container) {
        super(container);
    }

    @Override
    public int getMaxLayer() {
        return getLayer() + Ordering.natural().max(Iterables.concat(Collections.singleton(0),
                Iterables.transform(getChildren(), new Function<GuiElement, Integer>() {

                    @Nullable
                    @Override
                    public Integer apply(GuiElement e) {
                        return e instanceof ComposedGuiElement ? ((ComposedGuiElement) e).getMaxLayer() : e.getLayer();
                    }
                })));
    }

    @Override
    public <C> Object forEach(Class<C> ofType, Call call, java.util.function.Function<C, Object> method) {
        Object handled = null;
        for (int layer = getMaxLayer(); layer >= 0; layer--) {
            handled = forEach(layer, ofType, call, method);
            if (call.isDone(handled)) {
                break;
            }
        }
        return handled;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <C> Object forEach(int layer, Class<C> ofType, Call call, java.util.function.Function<C, Object> method) {
        Object handled = null;
        if (ofType.isInstance(this) && getLayer() == layer) {
            handled = invoke(this, ofType, method);
            if (call.isDone(handled)) {
                return handled;
            }
        }
        for (final GuiElement element : getChildren()) {
            if (element instanceof ComposedGuiElement) {
                ComposedGuiElement<?> composed = (ComposedGuiElement<?>) element;
                if (layer <= composed.getMaxLayer()) {
                    handled = composed.forEach(layer - composed.getLayer(), ofType, call, method);
                }
            } else if (ofType.isInstance(element) && element.getLayer() == layer) {
                handled = invoke(element, ofType, method);
            }
            if (call.isDone(handled)) {
                break;
            }
        }
        return handled;
    }

    @SuppressWarnings("unchecked")
    private <C> Object invoke(final GuiElement element, Class<C> ofType, java.util.function.Function<C, Object> method) {
        try {
            return method.apply((C) element);
        } catch (Throwable e) {
            CrashReport crash = CrashReport.makeCrashReport(e, "Calling Gui method");
            CrashReportCategory category = crash.makeCategory("Gui");
            category.addCrashSection("Type", ofType.getName());
            category.addCrashSectionCallable("ComposedElement", AbstractComposedGuiElement.this::toString);
            category.addCrashSectionCallable("Element", element::toString);
            throw new ReportedException(crash);
        }
    }
}
