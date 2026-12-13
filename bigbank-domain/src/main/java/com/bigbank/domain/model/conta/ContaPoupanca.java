package com.bigbank.domain.model.conta;

import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Conta poupança com vedação de saldo negativo e rendimento mensal idempotente por {@link YearMonth}.
 */
public final class ContaPoupanca extends Conta {

    private final TaxaPercentual taxaRendimentoMensal;
    private final int diaRendimento;
    private LocalDate dataUltimoRendimento;

    public ContaPoupanca(
            UUID id,
            long numeroConta,
            UUID clienteId,
            Dinheiro saldo,
            TaxaPercentual taxaRendimentoMensal,
            int diaRendimento,
            LocalDate dataUltimoRendimento,
            boolean ativa,
            Instant criadaEm
    ) {
        super(id, numeroConta, clienteId, ValidacaoException.exigirNaoNulo(saldo, "saldo").exigirNaoNegativo("saldo"), ativa, criadaEm);
        this.taxaRendimentoMensal = ValidacaoException.exigirNaoNulo(taxaRendimentoMensal, "taxaRendimentoMensal");
        ValidacaoException.exigir(
                diaRendimento >= 1 && diaRendimento <= 28,
                "Dia de rendimento deve estar entre 1 e 28."
        );
        this.diaRendimento = diaRendimento;
        this.dataUltimoRendimento = dataUltimoRendimento;
    }

    public static ContaPoupanca abrir(
            long numeroConta,
            UUID clienteId,
            TaxaPercentual taxaRendimentoMensal,
            int diaRendimento,
            Instant criadaEm
    ) {
        return new ContaPoupanca(
                UUID.randomUUID(),
                numeroConta,
                clienteId,
                Dinheiro.zero(),
                taxaRendimentoMensal,
                diaRendimento,
                null,
                true,
                criadaEm
        );
    }

    /**
     * Aplica rendimento mensal na data de aniversário da poupança, garantindo no máximo uma aplicação por mês-calendário.
     */
    public Dinheiro aplicarRendimento(LocalDate dataReferencia, Instant ocorridaEm) {
        exigirContaAtiva();
        ValidacaoException.exigirNaoNulo(dataReferencia, "dataReferencia");
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        if (dataReferencia.getDayOfMonth() != diaRendimento) {
            throw new RegraNegocioException(
                    "Rendimento só pode ser aplicado no dia " + diaRendimento + " de cada mês."
            );
        }

        YearMonth competenciaAtual = YearMonth.from(dataReferencia);
        if (dataUltimoRendimento != null && !competenciaAtual.isAfter(YearMonth.from(dataUltimoRendimento))) {
            throw new RegraNegocioException(
                    "Rendimento já aplicado para a competência " + competenciaAtual + " ou posterior."
            );
        }

        if (getSaldo().isZero() || taxaRendimentoMensal.isZero()) {
            return Dinheiro.zero();
        }

        Dinheiro rendimento = getSaldo().multiplicar(taxaRendimentoMensal.valorDecimal());
        if (rendimento.isZero()) {
            return Dinheiro.zero();
        }

        registrarCredito(
                TipoTransacao.RENDIMENTO,
                rendimento,
                "Rendimento mensal da poupança",
                null,
                ocorridaEm
        );
        this.dataUltimoRendimento = dataReferencia;
        return rendimento;
    }

    @Override
    public TipoConta getTipo() {
        return TipoConta.CONTA_POUPANCA;
    }

    @Override
    public Dinheiro saldoDisponivelParaSaque() {
        return getSaldo();
    }

    public TaxaPercentual getTaxaRendimentoMensal() {
        return taxaRendimentoMensal;
    }

    public int getDiaRendimento() {
        return diaRendimento;
    }

    public LocalDate getDataUltimoRendimento() {
        return dataUltimoRendimento;
    }
}
