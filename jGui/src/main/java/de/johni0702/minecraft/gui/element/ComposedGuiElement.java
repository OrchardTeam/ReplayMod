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

import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Function;

public interface ComposedGuiElement<T extends ComposedGuiElement<T>> extends GuiElement<T> {
    Collection<GuiElement> getChildren();

    enum Call {
        PLAIN, HANDLED, GETTER;

        public boolean isDone(Object result) {
            return this == HANDLED ? Boolean.TRUE.equals(result) : this == GETTER && result != null;
        }
    }

    <C> Object forEach(Class<C> ofType, Call call, Function<C, Object> method);
    <C> Object forEach(int layer, Class<C> ofType, Call call, Function<C, Object> method);

    default <C> void forEach(Class<C> ofType, Consumer<C> method) {
        forEach(ofType, Call.PLAIN, each -> {
            method.accept(each);
            return null;
        });
    }

    default <C> boolean forEachHandled(Class<C> ofType, Function<C, Boolean> method) {
        return Boolean.TRUE.equals(forEach(ofType, Call.HANDLED, method::apply));
    }

    @SuppressWarnings("unchecked")
    default <C, R> R forEachFirst(Class<C> ofType, Function<C, R> method) {
        return (R) forEach(ofType, Call.GETTER, method::apply);
    }

    /**
     * Returns the highest layer this element or any of its children take part in.
     * Events will be called for this composed jgui element for all layers between
     * layer 0 (inclusive) and the returned maximum layer (inclusive).
     * @return Highest layer relevant to this element
     */
    int getMaxLayer();
}
