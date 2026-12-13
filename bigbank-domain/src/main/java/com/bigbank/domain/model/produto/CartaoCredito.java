package com.bigbank.domain.model.produto;

import com.bigbank.domain.exception.LimiteExcedidoException;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;

import java.time.YearMonth;
import java.util.UUID;

/**
 * Produto de cartão de crédito com controle de limite total, fatura atual e limite disponível.
 */
public final class CartaoCredito extends ProdutoBancario {

    private final YearMonth validade;
    private Dinheiro limiteTotal;
    private Dinheiro faturaAtual;

    public CartaoCredito(
            UUID id,
            UUID clienteId,
            YearMonth validade,
            Dinheiro limiteTotal,
            Dinheiro faturaAtual,
            boolean ativo
    ) {
        super(id, clienteId, ativo);
        this.validade = ValidacaoException.exigirNaoNulo(validade, "validade");
        this.limiteTotal = ValidacaoException.exigirNaoNulo(limiteTotal, "limiteTotal")
                .exigirPositivo("limiteTotal");
        this.faturaAtual = ValidacaoException.exigirNaoNulo(faturaAtual, "faturaAtual")
                .exigirNaoNegativo("faturaAtual");
    }

    public static CartaoCredito contratar(UUID clienteId, YearMonth validade, Dinheiro limiteTotal) {
        return new CartaoCredito(
                UUID.randomUUID(),
                clienteId,
                validade,
                limiteTotal,
                Dinheiro.zero(),
                true
        );
    }

    public void realizarCompra(Dinheiro valor) {
        if (!isAtivo()) {
            throw new RegraNegocioException("Cartão de crédito inativo não permite compras.");
        }
        Dinheiro valorValidado = ValidacaoException.exigirNaoNulo(valor, "valor").exigirPositivo("valor");
        Dinheiro disponivel = getLimiteDisponivel();
        if (valorValidado.isMaiorQue(disponivel)) {
            throw new LimiteExcedidoException(
                    "Compra de " + valorValidado.valor() + " excede o limite disponível de " + disponivel.valor()
            );
        }
        this.faturaAtual = this.faturaAtual.somar(valorValidado);
    }

    public void pagarFatura(Dinheiro valor) {
        Dinheiro valorValidado = ValidacaoException.exigirNaoNulo(valor, "valor").exigirPositivo("valor");
        if (valorValidado.isMaiorQue(faturaAtual)) {
            throw new RegraNegocioException(
                    "Pagamento de " + valorValidado.valor() + " excede o valor da fatura atual (" + faturaAtual.valor() + ")."
            );
        }
        this.faturaAtual = this.faturaAtual.subtrair(valorValidado);
    }

    public void alterarLimite(Dinheiro novoLimite) {
        ValidacaoException.exigirNaoNulo(novoLimite, "novoLimite");
        if (!novoLimite.isPositivo()) {
            throw new RegraNegocioException("O novo limite do cartão deve ser maior que zero.");
        }
        if (faturaAtual.isMaiorQue(novoLimite)) {
            throw new RegraNegocioException(
                    "O novo limite (" + novoLimite.valor() + ") não pode ser inferior à fatura atual (" + faturaAtual.valor() + ")."
            );
        }
        this.limiteTotal = novoLimite;
    }

    @Override
    public void cancelar() {
        if (faturaAtual.isPositivo()) {
            throw new RegraNegocioException(
                    "Não é possível cancelar cartão com fatura em aberto (" + faturaAtual.valor() + ")."
            );
        }
        desativarSemValidacao();
    }

    @Override
    public TipoProduto getTipoProduto() {
        return TipoProduto.CARTAO_CREDITO;
    }

    @Override
    public String getDescricao() {
        return "Cartão de Crédito (validade " + validade + ")";
    }

    public YearMonth getValidade() {
        return validade;
    }

    public Dinheiro getLimiteTotal() {
        return limiteTotal;
    }

    public Dinheiro getFaturaAtual() {
        return faturaAtual;
    }

    public Dinheiro getLimiteDisponivel() {
        Dinheiro disponivel = limiteTotal.subtrair(faturaAtual);
        return disponivel.isNegativo() ? Dinheiro.zero() : disponivel;
    }
}
