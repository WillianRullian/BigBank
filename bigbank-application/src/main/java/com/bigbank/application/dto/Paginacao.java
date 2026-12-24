package com.bigbank.application.dto;

import com.bigbank.domain.exception.ValidacaoException;

/**
 * Parâmetros de paginação independentes de framework para consultas de listagem.
 */
public record Paginacao(int pagina, int tamanho) {

    public static final int PAGINA_PADRAO = 0;
    public static final int TAMANHO_PADRAO = 20;
    public static final int TAMANHO_MAXIMO = 100;

    public Paginacao {
        if (pagina < 0) {
            throw new ValidacaoException("O número da página não pode ser negativo.");
        }
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO) {
            throw new ValidacaoException("O tamanho da página deve estar entre 1 e " + TAMANHO_MAXIMO + ".");
        }
    }

    public static Paginacao of(Integer pagina, Integer tamanho) {
        return new Paginacao(
                pagina != null ? pagina : PAGINA_PADRAO,
                tamanho != null ? tamanho : TAMANHO_PADRAO
        );
    }
}
