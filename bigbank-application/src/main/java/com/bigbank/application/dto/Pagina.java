package com.bigbank.application.dto;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Resultado paginado independente de framework.
 */
public record Pagina<T>(
        List<T> conteudo,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas,
        boolean possuiProxima,
        boolean possuiAnterior
) {

    public Pagina {
        conteudo = List.copyOf(Objects.requireNonNull(conteudo, "conteudo"));
    }

    public <R> Pagina<R> map(Function<T, R> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return new Pagina<>(
                conteudo.stream().map(mapper).toList(),
                pagina,
                tamanho,
                totalElementos,
                totalPaginas,
                possuiProxima,
                possuiAnterior
        );
    }
}
