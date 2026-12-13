package com.bigbank.domain.exception;

/**
 * Indica saldo (e eventual cheque especial) insuficiente para debitar a operação solicitada.
 */
public class SaldoInsuficienteException extends RegraNegocioException {

    public SaldoInsuficienteException(String message) {
        super(message);
    }

    public SaldoInsuficienteException(String message, Throwable cause) {
        super(message, cause);
    }
}
