package com.bigbank.domain.exception;

/**
 * Indica falha de validação estrutural ou de formato em parâmetros e Value Objects do domínio.
 */
public class ValidacaoException extends DomainException {

    public ValidacaoException(String message) {
        super(message);
    }

    public ValidacaoException(String message, Throwable cause) {
        super(message, cause);
    }

    public static <T> T exigirNaoNulo(T valor, String campo) {
        if (valor == null) {
            throw new ValidacaoException(campo + " não pode ser nulo.");
        }
        return valor;
    }

    public static String exigirTextoObrigatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new ValidacaoException(campo + " não pode ser nulo ou em branco.");
        }
        return valor.trim();
    }

    public static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new ValidacaoException(mensagem);
        }
    }
}
