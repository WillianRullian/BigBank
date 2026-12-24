package com.bigbank.application.exception;

/**
 * Lançada quando o ator autenticado não possui permissão para acessar ou operar sobre um recurso.
 */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String message) {
        super(message);
    }
}
