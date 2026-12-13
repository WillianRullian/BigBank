package com.bigbank.domain.model.produto;

import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.UUID;

/**
 * Produto de investimento com projeção de retorno por juros compostos mensais ({@link MathContext#DECIMAL128}).
 */
public final class Investimento extends ProdutoBancario {

    private final String nomeAtivo;
    private final Dinheiro valorInicial;
    private final TaxaPercentual taxaRendimentoMensal;

    public Investimento(
            UUID id,
            UUID clienteId,
            String nomeAtivo,
            Dinheiro valorInicial,
            TaxaPercentual taxaRendimentoMensal,
            boolean ativo
    ) {
        super(id, clienteId, ativo);
        this.nomeAtivo = ValidacaoException.exigirTextoObrigatorio(nomeAtivo, "nomeAtivo");
        this.valorInicial = ValidacaoException.exigirNaoNulo(valorInicial, "valorInicial")
                .exigirPositivo("valorInicial");
        this.taxaRendimentoMensal = ValidacaoException.exigirNaoNulo(taxaRendimentoMensal, "taxaRendimentoMensal");
    }

    public static Investimento contratar(
            UUID clienteId,
            String nomeAtivo,
            Dinheiro valorInicial,
            TaxaPercentual taxaRendimentoMensal
    ) {
        return new Investimento(
                UUID.randomUUID(),
                clienteId,
                nomeAtivo,
                valorInicial,
                taxaRendimentoMensal,
                true
        );
    }

    /**
     * Projeta o montante acumulado após {@code meses} capitalizações mensais:
     * {@code VF = VP * (1 + i)^meses}.
     */
    public Dinheiro projetarValorAposMeses(int meses) {
        ValidacaoException.exigir(meses >= 0, "Quantidade de meses não pode ser negativa.");
        if (meses == 0 || taxaRendimentoMensal.isZero()) {
            return valorInicial;
        }
        BigDecimal fator = BigDecimal.ONE
                .add(taxaRendimentoMensal.valorDecimal(), MathContext.DECIMAL128)
                .pow(meses, MathContext.DECIMAL128);
        return new Dinheiro(valorInicial.valor().multiply(fator, MathContext.DECIMAL128));
    }

    @Override
    public TipoProduto getTipoProduto() {
        return TipoProduto.INVESTIMENTO;
    }

    @Override
    public String getDescricao() {
        return "Investimento - " + nomeAtivo;
    }

    public String getNomeAtivo() {
        return nomeAtivo;
    }

    public Dinheiro getValorInicial() {
        return valorInicial;
    }

    public TaxaPercentual getTaxaRendimentoMensal() {
        return taxaRendimentoMensal;
    }
}
