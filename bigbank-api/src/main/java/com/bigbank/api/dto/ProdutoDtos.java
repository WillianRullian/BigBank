package com.bigbank.api.dto;

import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.Emprestimo;
import com.bigbank.domain.model.produto.Investimento;
import com.bigbank.domain.model.produto.ProdutoBancario;
import com.bigbank.domain.model.produto.Seguro;
import com.bigbank.domain.model.produto.TipoProduto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public final class ProdutoDtos {

    private ProdutoDtos() {
    }

    public record ContratarCartaoRequest(
            @NotNull UUID clienteId,
            @NotNull YearMonth validade,
            @NotNull @Positive BigDecimal limiteTotal
    ) {
    }

    public record ValorCartaoRequest(
            @NotNull @Positive BigDecimal valor
    ) {
    }

    public record PagarFaturaRequest(
            @Positive long numeroContaPagamento,
            @NotNull @Positive BigDecimal valor
    ) {
    }

    public record AlterarLimiteRequest(
            @NotNull @Positive BigDecimal novoLimite
    ) {
    }

    public record ContratarEmprestimoRequest(
            @NotNull UUID clienteId,
            @NotNull @Positive BigDecimal valorPrincipal,
            @NotNull @PositiveOrZero BigDecimal taxaJurosMensalPercentual,
            @Min(1) @Max(360) int parcelas
    ) {
    }

    public record SimularEmprestimoRequest(
            @NotNull @Positive BigDecimal valorPrincipal,
            @NotNull @PositiveOrZero BigDecimal taxaJurosMensalPercentual,
            @Min(1) @Max(360) int parcelas
    ) {
    }

    public record ContratarInvestimentoRequest(
            @NotNull UUID clienteId,
            @NotBlank String nomeAtivo,
            @NotNull @Positive BigDecimal valorInicial,
            @NotNull @PositiveOrZero BigDecimal rendimentoMensalPercentual
    ) {
    }

    public record ContratarSeguroRequest(
            @NotNull UUID clienteId,
            @NotBlank String tipoSeguro,
            @NotNull @Positive BigDecimal valorMensal,
            @NotNull @Positive BigDecimal cobertura
    ) {
    }

    public record ProjecaoInvestimentoResponse(
            UUID investimentoId,
            int meses,
            BigDecimal valorProjetado
    ) {
    }

    public record ProdutoResponse(
            UUID id,
            UUID clienteId,
            TipoProduto tipo,
            String descricao,
            boolean ativo,
            YearMonth validadeCartao,
            BigDecimal limiteTotal,
            BigDecimal faturaAtual,
            BigDecimal limiteDisponivel,
            BigDecimal valorPrincipal,
            BigDecimal taxaJurosMensalDecimal,
            Integer parcelas,
            Integer parcelasPagas,
            BigDecimal valorParcela,
            String nomeAtivo,
            BigDecimal valorInicial,
            BigDecimal taxaRendimentoMensalDecimal,
            String tipoSeguro,
            BigDecimal valorMensal,
            BigDecimal cobertura
    ) {
        public static ProdutoResponse from(ProdutoBancario produto) {
            return switch (produto) {
                case CartaoCredito cc -> new ProdutoResponse(
                        cc.getId(), cc.getClienteId(), cc.getTipoProduto(), cc.getDescricao(), cc.isAtivo(),
                        cc.getValidade(), cc.getLimiteTotal().valor(), cc.getFaturaAtual().valor(),
                        cc.getLimiteDisponivel().valor(),
                        null, null, null, null, null,
                        null, null, null,
                        null, null, null
                );
                case Emprestimo emp -> new ProdutoResponse(
                        emp.getId(), emp.getClienteId(), emp.getTipoProduto(), emp.getDescricao(), emp.isAtivo(),
                        null, null, null, null,
                        emp.getValorPrincipal().valor(), emp.getTaxaJurosMensal().valorDecimal(),
                        emp.getParcelas(), emp.getParcelasPagas(), emp.calcularValorParcela().valor(),
                        null, null, null,
                        null, null, null
                );
                case Investimento inv -> new ProdutoResponse(
                        inv.getId(), inv.getClienteId(), inv.getTipoProduto(), inv.getDescricao(), inv.isAtivo(),
                        null, null, null, null,
                        null, null, null, null, null,
                        inv.getNomeAtivo(), inv.getValorInicial().valor(), inv.getTaxaRendimentoMensal().valorDecimal(),
                        null, null, null
                );
                case Seguro seg -> new ProdutoResponse(
                        seg.getId(), seg.getClienteId(), seg.getTipoProduto(), seg.getDescricao(), seg.isAtivo(),
                        null, null, null, null,
                        null, null, null, null, null,
                        null, null, null,
                        seg.getTipoSeguro(), seg.getValorMensal().valor(), seg.getCobertura().valor()
                );
            };
        }
    }
}
