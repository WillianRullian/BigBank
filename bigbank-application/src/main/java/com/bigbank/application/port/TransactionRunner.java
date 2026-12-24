package com.bigbank.application.port;

import java.util.function.Supplier;

public interface TransactionRunner {

    <T> T execute(Supplier<T> action);

    default void executeVoid(Runnable action) {
        execute(() -> {
            action.run();
            return null;
        });
    }

    default <T> T executeReadOnly(Supplier<T> action) {
        return execute(action);
    }
}
