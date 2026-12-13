package com.bigbank.domain.exception;

/**
 * Exceção base para violações de invariantes e regras do domínio BigBank.
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
