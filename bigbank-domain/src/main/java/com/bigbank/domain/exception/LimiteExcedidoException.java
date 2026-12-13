package com.bigbank.domain.exception;

/**
 * Indica tentativa de operação que ultrapassa o limite disponível do produto financeiro.
 */
public class LimiteExcedidoException extends RegraNegocioException {

    public LimiteExcedidoException(String message) {
        super(message);
    }

    public LimiteExcedidoException(String message, Throwable cause) {
        super(message, cause);
    }
}
