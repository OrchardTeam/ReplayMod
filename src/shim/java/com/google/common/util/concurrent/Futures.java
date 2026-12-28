package com.google.common.util.concurrent;

public class Futures {
    public static <V> void addCallback(ListenableFuture<V> future, FutureCallback<? super V> callback) {
        future.addCallback(callback);
    }
}
