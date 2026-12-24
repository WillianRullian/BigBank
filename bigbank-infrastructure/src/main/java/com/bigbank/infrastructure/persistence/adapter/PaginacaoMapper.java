package com.bigbank.infrastructure.persistence.adapter;

import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.function.Function;

/**
 * Traduz contratos de paginação da camada de aplicação para tipos do Spring Data.
 */
final class PaginacaoMapper {

    private PaginacaoMapper() {
    }

    static Pageable toPageable(Paginacao paginacao, Sort sort) {
        return PageRequest.of(paginacao.pagina(), paginacao.tamanho(), sort);
    }

    static <E, D> Pagina<D> toPagina(Page<E> page, Function<E, D> mapper) {
        return new Pagina<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext(),
                page.hasPrevious()
        );
    }
}
