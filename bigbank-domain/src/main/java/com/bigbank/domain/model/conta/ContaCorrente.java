package com.bigbank.domain.model.conta;

import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;

import java.time.Instant;
import java.util.UUID;

/**
 * Conta corrente com suporte a cheque especial e cobrança de taxa de manutenção mensal.
 */
public final class ContaCorrente extends Conta {

    private final Dinheiro limiteChequeEspecial;
    private final Dinheiro taxaManutencaoMensal;

    public ContaCorrente(
            UUID id,
            long numeroConta,
            UUID clienteId,
            Dinheiro saldo,
            Dinheiro limiteChequeEspecial,
            Dinheiro taxaManutencaoMensal,
            boolean ativa,
            Instant criadaEm
    ) {
        super(id, numeroConta, clienteId, saldo, ativa, criadaEm);
        this.limiteChequeEspecial = ValidacaoException.exigirNaoNulo(limiteChequeEspecial, "limiteChequeEspecial")
                .exigirNaoNegativo("limiteChequeEspecial");
        this.taxaManutencaoMensal = ValidacaoException.exigirNaoNulo(taxaManutencaoMensal, "taxaManutencaoMensal")
                .exigirNaoNegativo("taxaManutencaoMensal");
    }

    public static ContaCorrente abrir(
            long numeroConta,
            UUID clienteId,
            Dinheiro limiteChequeEspecial,
            Dinheiro taxaManutencaoMensal,
            Instant criadaEm
    ) {
        return new ContaCorrente(
                UUID.randomUUID(),
                numeroConta,
                clienteId,
                Dinheiro.zero(),
                limiteChequeEspecial,
                taxaManutencaoMensal,
                true,
                criadaEm
        );
    }

    public void aplicarTaxaManutencao(Instant ocorridaEm) {
        exigirContaAtiva();
        ValidacaoException.exigirNaoNulo(ocorridaEm, "ocorridaEm");

        if (taxaManutencaoMensal.isZero()) {
            return;
        }
        exigirSaldoDisponivel(taxaManutencaoMensal);
        registrarDebito(
                TipoTransacao.TAXA_MANUTENCAO,
                taxaManutencaoMensal,
                "Taxa de manutenção mensal",
                null,
                ocorridaEm
        );
    }

    @Override
    public TipoConta getTipo() {
        return TipoConta.CONTA_CORRENTE;
    }

    @Override
    public Dinheiro saldoDisponivelParaSaque() {
        Dinheiro disponivel = getSaldo().somar(limiteChequeEspecial);
        return disponivel.isNegativo() ? Dinheiro.zero() : disponivel;
    }

    public Dinheiro getLimiteChequeEspecial() {
        return limiteChequeEspecial;
    }

    public Dinheiro getTaxaManutencaoMensal() {
        return taxaManutencaoMensal;
    }
}
