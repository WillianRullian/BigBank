package com.bigbank.application.dto;

import com.bigbank.domain.model.conta.TipoConta;
import com.bigbank.domain.model.produto.TipoProduto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Consolidação gerencial agregada via SQL para o painel do gestor.
 * <p>
 * Nota: {@code transacoesUltimas24h} e {@code volumeUltimas24h} representam lançamentos brutos
 * no livro-razão entre contas (contabilizando ambas as pontas de transferências internas).
 */
public record ResumoGestorDto(
        long totalClientesAtivos,
        long totalContasAtivas,
        BigDecimal saldoTotalSobCustodia,
        List<ResumoContasPorTipo> contasPorTipo,
        long totalProdutosAtivos,
        List<ResumoProdutosPorTipo> produtosPorTipo,
        long transacoesUltimas24h,
        BigDecimal volumeUltimas24h
) {

    public ResumoGestorDto {
        contasPorTipo = contasPorTipo != null ? List.copyOf(contasPorTipo) : List.of();
        produtosPorTipo = produtosPorTipo != null ? List.copyOf(produtosPorTipo) : List.of();
    }

    public record ResumoContasPorTipo(
            TipoConta tipo,
            long quantidade,
            BigDecimal saldoTotal
    ) {
    }

    public record ResumoProdutosPorTipo(
            TipoProduto tipo,
            long quantidade
    ) {
    }
}
