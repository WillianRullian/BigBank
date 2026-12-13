package com.bigbank.application.exception;

/**
 * Lançada quando credenciais inválidas ou usuário inativo impedem a autenticação.
 */
public class AutenticacaoException extends RuntimeException {

    public AutenticacaoException(String message) {
        super(message);
    }
}
