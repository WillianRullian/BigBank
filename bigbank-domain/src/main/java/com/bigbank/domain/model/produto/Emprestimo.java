package com.bigbank.domain.model.produto;

import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.UUID;

/**
 * Empréstimo bancário amortizado pela Tabela Price com precisão {@link MathContext#DECIMAL128}.
 */
public final class Emprestimo extends ProdutoBancario {

    private static final int MIN_PARCELAS = 1;
    private static final int MAX_PARCELAS = 360;

    private final Dinheiro valorPrincipal;
    private final TaxaPercentual taxaJurosMensal;
    private final int parcelas;
    private int parcelasPagas;

    public Emprestimo(
            UUID id,
            UUID clienteId,
            Dinheiro valorPrincipal,
            TaxaPercentual taxaJurosMensal,
            int parcelas,
            int parcelasPagas,
            boolean ativo
    ) {
        super(id, clienteId, ativo);
        this.valorPrincipal = ValidacaoException.exigirNaoNulo(valorPrincipal, "valorPrincipal")
                .exigirPositivo("valorPrincipal");
        this.taxaJurosMensal = ValidacaoException.exigirNaoNulo(taxaJurosMensal, "taxaJurosMensal");
        ValidacaoException.exigir(
                parcelas >= MIN_PARCELAS && parcelas <= MAX_PARCELAS,
                "Quantidade de parcelas deve estar entre 1 e 360."
        );
        ValidacaoException.exigir(
                parcelasPagas >= 0 && parcelasPagas <= parcelas,
                "Quantidade de parcelas pagas deve estar entre 0 e o total de parcelas."
        );
        this.parcelas = parcelas;
        this.parcelasPagas = parcelasPagas;
    }

    public static Emprestimo contratar(
            UUID clienteId,
            Dinheiro valorPrincipal,
            TaxaPercentual taxaJurosMensal,
            int parcelas
    ) {
        return new Emprestimo(
                UUID.randomUUID(),
                clienteId,
                valorPrincipal,
                taxaJurosMensal,
                parcelas,
                0,
                true
        );
    }

    /**
     * Calcula o valor da parcela fixa segundo a Tabela Price:
     * {@code PMT = P * [i * (1 + i)^n] / [(1 + i)^n - 1]}, ou {@code P / n} quando a taxa for zero.
     */
    public Dinheiro calcularValorParcela() {
        if (taxaJurosMensal.isZero()) {
            BigDecimal parcelaSemJuros = valorPrincipal.valor()
                    .divide(BigDecimal.valueOf(parcelas), MathContext.DECIMAL128);
            return new Dinheiro(parcelaSemJuros);
        }

        BigDecimal taxa = taxaJurosMensal.valorDecimal();
        BigDecimal fatorPotencia = BigDecimal.ONE.add(taxa, MathContext.DECIMAL128)
                .pow(parcelas, MathContext.DECIMAL128);
        BigDecimal numerador = taxa.multiply(fatorPotencia, MathContext.DECIMAL128);
        BigDecimal denominador = fatorPotencia.subtract(BigDecimal.ONE, MathContext.DECIMAL128);
        BigDecimal parcela = valorPrincipal.valor()
                .multiply(numerador, MathContext.DECIMAL128)
                .divide(denominador, MathContext.DECIMAL128);
        return new Dinheiro(parcela);
    }

    public Dinheiro calcularValorTotal() {
        return calcularValorParcela().multiplicar(BigDecimal.valueOf(parcelas));
    }

    public Dinheiro calcularTotalJuros() {
        Dinheiro juros = calcularValorTotal().subtrair(valorPrincipal);
        return juros.isNegativo() ? Dinheiro.zero() : juros;
    }

    public void registrarPagamentoParcela() {
        if (!isAtivo()) {
            throw new RegraNegocioException("Empréstimo já está quitado ou inativo.");
        }
        if (parcelasPagas >= parcelas) {
            throw new RegraNegocioException("Todas as parcelas do empréstimo já foram pagas.");
        }
        this.parcelasPagas++;
        if (this.parcelasPagas == this.parcelas) {
            desativarSemValidacao();
        }
    }

    @Override
    public void cancelar() {
        if (parcelasPagas < parcelas) {
            throw new RegraNegocioException(
                    "Não é possível cancelar empréstimo com parcelas pendentes (" + (parcelas - parcelasPagas) + ")."
            );
        }
        desativarSemValidacao();
    }

    @Override
    public TipoProduto getTipoProduto() {
        return TipoProduto.EMPRESTIMO;
    }

    @Override
    public String getDescricao() {
        return "Empréstimo (" + parcelas + " parcelas)";
    }

    public Dinheiro getValorPrincipal() {
        return valorPrincipal;
    }

    public TaxaPercentual getTaxaJurosMensal() {
        return taxaJurosMensal;
    }

    public int getParcelas() {
        return parcelas;
    }

    public int getParcelasPagas() {
        return parcelasPagas;
    }
}
