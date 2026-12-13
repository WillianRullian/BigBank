package com.bigbank.domain.model.produto;

import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;

import java.util.UUID;

/**
 * Produto de seguro contratado com prêmio mensal e valor de cobertura positivos.
 */
public final class Seguro extends ProdutoBancario {

    private final String tipoSeguro;
    private final Dinheiro valorMensal;
    private final Dinheiro cobertura;

    public Seguro(
            UUID id,
            UUID clienteId,
            String tipoSeguro,
            Dinheiro valorMensal,
            Dinheiro cobertura,
            boolean ativo
    ) {
        super(id, clienteId, ativo);
        this.tipoSeguro = ValidacaoException.exigirTextoObrigatorio(tipoSeguro, "tipoSeguro");
        this.valorMensal = ValidacaoException.exigirNaoNulo(valorMensal, "valorMensal")
                .exigirPositivo("valorMensal");
        this.cobertura = ValidacaoException.exigirNaoNulo(cobertura, "cobertura")
                .exigirPositivo("cobertura");
    }

    public static Seguro contratar(
            UUID clienteId,
            String tipoSeguro,
            Dinheiro valorMensal,
            Dinheiro cobertura
    ) {
        return new Seguro(
                UUID.randomUUID(),
                clienteId,
                tipoSeguro,
                valorMensal,
                cobertura,
                true
        );
    }

    @Override
    public TipoProduto getTipoProduto() {
        return TipoProduto.SEGURO;
    }

    @Override
    public String getDescricao() {
        return "Seguro - " + tipoSeguro;
    }

    public String getTipoSeguro() {
        return tipoSeguro;
    }

    public Dinheiro getValorMensal() {
        return valorMensal;
    }

    public Dinheiro getCobertura() {
        return cobertura;
    }
}
