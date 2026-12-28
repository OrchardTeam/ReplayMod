package com.google.common.util.concurrent;

import java.util.ArrayList;
import java.util.List;

public class SettableFuture<V> implements ListenableFuture<V> {
    private final List<FutureCallback<? super V>> callbacks = new ArrayList<>();
    private boolean done;
    private boolean cancelled;
    private V value;
    private Throwable error;

    public static <V> SettableFuture<V> create() {
        return new SettableFuture<>();
    }

    public boolean set(V value) {
        return finish(value, null);
    }

    public boolean setException(Throwable error) {
        return finish(null, error);
    }

    private boolean finish(V value, Throwable error) {
        if (done) {
            return false;
        }
        done = true;
        this.value = value;
        this.error = error;
        callbacks.forEach(this::call);
        callbacks.clear();
        return true;
    }

    private void call(FutureCallback<? super V> callback) {
        if (error != null) {
            callback.onFailure(error);
        } else {
            callback.onSuccess(value);
        }
    }

    @Override
    public void addCallback(FutureCallback<? super V> callback) {
        if (done) {
            call(callback);
        } else {
            callbacks.add(callback);
        }
    }

    @Override
    public boolean isDone() {
        return done;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public boolean cancel(boolean interrupt) {
        if (done) {
            return false;
        }
        cancelled = true;
        return set(null);
    }
}
