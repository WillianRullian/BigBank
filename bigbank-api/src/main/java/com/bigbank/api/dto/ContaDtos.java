package com.bigbank.api.dto;

import com.bigbank.application.dto.TitularResumoDto;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.conta.TipoConta;
import com.bigbank.domain.model.conta.TipoTransacao;
import com.bigbank.domain.model.conta.Transacao;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class ContaDtos {

    private ContaDtos() {
    }

    public record AbrirContaCorrenteRequest(
            @NotNull UUID clienteId,
            @NotNull @PositiveOrZero BigDecimal limiteChequeEspecial,
            @NotNull @PositiveOrZero BigDecimal taxaManutencaoMensal
    ) {
    }

    public record AbrirContaPoupancaRequest(
            @NotNull UUID clienteId,
            @NotNull @PositiveOrZero BigDecimal taxaRendimentoPercentual,
            @Min(1) @Max(28) int diaRendimento
    ) {
    }

    public record ValorOperacaoRequest(
            @NotNull @Positive BigDecimal valor
    ) {
    }

    public record TransferenciaRequest(
            @Positive long contaOrigem,
            @Positive long contaDestino,
            @NotNull @Positive BigDecimal valor,
            @NotBlank String descricao
    ) {
    }

    public record ContaResponse(
            UUID id,
            long numeroConta,
            UUID clienteId,
            TipoConta tipo,
            BigDecimal saldo,
            BigDecimal saldoDisponivelParaSaque,
            BigDecimal limiteChequeEspecial,
            BigDecimal taxaManutencaoMensal,
            BigDecimal taxaRendimentoMensalDecimal,
            Integer diaRendimento,
            LocalDate dataUltimoRendimento,
            boolean ativa,
            Instant criadaEm
    ) {
        public static ContaResponse from(Conta conta) {
            return switch (conta) {
                case ContaCorrente cc -> new ContaResponse(
                        cc.getId(),
                        cc.getNumeroConta(),
                        cc.getClienteId(),
                        cc.getTipo(),
                        cc.getSaldo().valor(),
                        cc.saldoDisponivelParaSaque().valor(),
                        cc.getLimiteChequeEspecial().valor(),
                        cc.getTaxaManutencaoMensal().valor(),
                        null,
                        null,
                        null,
                        cc.isAtiva(),
                        cc.getCriadaEm()
                );
                case ContaPoupanca cp -> new ContaResponse(
                        cp.getId(),
                        cp.getNumeroConta(),
                        cp.getClienteId(),
                        cp.getTipo(),
                        cp.getSaldo().valor(),
                        cp.saldoDisponivelParaSaque().valor(),
                        null,
                        null,
                        cp.getTaxaRendimentoMensal().valorDecimal(),
                        cp.getDiaRendimento(),
                        cp.getDataUltimoRendimento(),
                        cp.isAtiva(),
                        cp.getCriadaEm()
                );
            };
        }
    }

    public record TransacaoResponse(
            UUID id,
            long numeroConta,
            TipoTransacao tipo,
            BigDecimal valor,
            BigDecimal saldoAnterior,
            BigDecimal saldoPosterior,
            String descricao,
            UUID referenciaTransferenciaId,
            Instant ocorridaEm
    ) {
        public static TransacaoResponse from(Transacao tx) {
            return new TransacaoResponse(
                    tx.id(),
                    tx.numeroConta(),
                    tx.tipo(),
                    tx.valor().valor(),
                    tx.saldoAnterior().valor(),
                    tx.saldoPosterior().valor(),
                    tx.descricao(),
                    tx.referenciaTransferenciaId(),
                    tx.ocorridaEm()
            );
        }
    }

    public record TransferenciaResponse(
            UUID transferenciaId,
            long contaOrigem,
            long contaDestino,
            BigDecimal valor
    ) {
    }

    public record RendimentoResponse(
            long numeroConta,
            BigDecimal rendimentoAplicado
    ) {
    }

    public record TitularResumoResponse(
            long numeroConta,
            TipoConta tipo,
            boolean ativa,
            String nomeTitular,
            String cpfMascarado
    ) {
        public static TitularResumoResponse from(TitularResumoDto dto) {
            return new TitularResumoResponse(
                    dto.numeroConta(),
                    dto.tipo(),
                    dto.ativa(),
                    dto.nomeTitular(),
                    dto.cpfMascarado()
            );
        }
    }
}
