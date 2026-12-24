package com.bigbank.infrastructure.transaction;

import com.bigbank.application.port.TransactionRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

@Component
public class SpringTransactionRunner implements TransactionRunner {

    private final TransactionTemplate txTemplate;
    private final TransactionTemplate readOnlyTxTemplate;

    public SpringTransactionRunner(PlatformTransactionManager transactionManager) {
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.readOnlyTxTemplate = new TransactionTemplate(transactionManager);
        this.readOnlyTxTemplate.setReadOnly(true);
    }

    @Override
    public <T> T execute(Supplier<T> action) {
        return txTemplate.execute(status -> action.get());
    }

    @Override
    public void executeVoid(Runnable action) {
        txTemplate.executeWithoutResult(status -> action.run());
    }

    @Override
    public <T> T executeReadOnly(Supplier<T> action) {
        return readOnlyTxTemplate.execute(status -> action.get());
    }
}
