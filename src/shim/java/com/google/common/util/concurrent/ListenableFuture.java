package com.google.common.util.concurrent;

public interface ListenableFuture<V> {
    boolean isDone();

    boolean isCancelled();

    boolean cancel(boolean interrupt);

    void addCallback(FutureCallback<? super V> callback);
}
