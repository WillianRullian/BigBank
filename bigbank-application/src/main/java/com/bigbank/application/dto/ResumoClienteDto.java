package com.bigbank.application.dto;

import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.model.produto.ProdutoBancario;
import com.bigbank.domain.model.usuario.Cliente;

import java.math.BigDecimal;
import java.util.List;

/**
 * Consolidação financeira individual para o painel do cliente.
 */
public record ResumoClienteDto(
        Cliente cliente,
        BigDecimal saldoTotalContas,
        int quantidadeContasAtivas,
        BigDecimal faturaTotalCartoes,
        BigDecimal limiteDisponivelTotalCartoes,
        int quantidadeProdutosAtivos,
        List<Conta> contas,
        List<ProdutoBancario> produtos,
        List<Transacao> ultimasTransacoes
) {

    public ResumoClienteDto {
        contas = contas != null ? List.copyOf(contas) : List.of();
        produtos = produtos != null ? List.copyOf(produtos) : List.of();
        ultimasTransacoes = ultimasTransacoes != null ? List.copyOf(ultimasTransacoes) : List.of();
    }
}
