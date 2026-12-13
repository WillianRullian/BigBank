package com.bigbank.infrastructure.transaction;

import com.bigbank.application.port.TransactionRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

@Component
public class SpringTransactionRunner implements TransactionRunner {

    @Override
    @Transactional
    public <T> T execute(Supplier<T> action) {
        return action.get();
    }
}
