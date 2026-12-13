package com.bigbank.domain.exception;

/**
 * Indica violação de uma regra de negócio bancária durante uma operação do domínio.
 */
public class RegraNegocioException extends DomainException {

    public RegraNegocioException(String message) {
        super(message);
    }

    public RegraNegocioException(String message, Throwable cause) {
        super(message, cause);
    }
}
