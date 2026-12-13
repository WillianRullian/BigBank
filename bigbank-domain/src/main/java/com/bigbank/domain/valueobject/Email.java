package com.bigbank.domain.valueobject;

import com.bigbank.domain.exception.ValidacaoException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Value Object imutável para endereço de e-mail normalizado em letras minúsculas e sem espaços nas extremidades.
 */
public record Email(String valor) {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[a-z0-9._%+-]+@(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}$");

    public Email {
        String normalizado = ValidacaoException.exigirTextoObrigatorio(valor, "E-mail")
                .toLowerCase(Locale.ROOT);
        ValidacaoException.exigir(EMAIL_PATTERN.matcher(normalizado).matches(), "E-mail em formato inválido.");
        valor = normalizado;
    }
}
