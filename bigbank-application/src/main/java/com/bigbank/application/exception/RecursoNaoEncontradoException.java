package com.bigbank.application.exception;

/**
 * Lançada quando uma entidade ou agregado solicitado não existe no repositório.
 */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String message) {
        super(message);
    }
}
