package com.bigbank.application.exception;

/**
 * Lançada quando uma operação entra em conflito com o estado atual (ex.: CPF ou e-mail já cadastrado).
 */
public class ConflitoNegocioException extends RuntimeException {

    public ConflitoNegocioException(String message) {
        super(message);
    }
}
