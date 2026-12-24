package com.bigbank.api.dto;

import com.bigbank.application.dto.Pagina;

import java.util.List;
import java.util.function.Function;

/**
 * Contrato HTTP padronizado para respostas paginadas da API.
 */
public record PaginaResponse<T>(
        List<T> itens,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas,
        boolean possuiProxima,
        boolean possuiAnterior
) {

    public static <D, R> PaginaResponse<R> from(Pagina<D> pagina, Function<D, R> mapper) {
        return new PaginaResponse<>(
                pagina.conteudo().stream().map(mapper).toList(),
                pagina.pagina(),
                pagina.tamanho(),
                pagina.totalElementos(),
                pagina.totalPaginas(),
                pagina.possuiProxima(),
                pagina.possuiAnterior()
        );
    }
}
