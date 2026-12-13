package com.bigbank.infrastructure.persistence.jpa.entity;

import com.bigbank.domain.model.produto.TipoProduto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "produtos_bancarios")
public class ProdutoBancarioJpaEntity {

    @Id
    private UUID id;

    @Column(name = "cliente_id", nullable = false)
    private UUID clienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoProduto tipo;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "validade_cartao", length = 7)
    private String validadeCartao;

    @Column(name = "limite_total", precision = 19, scale = 2)
    private BigDecimal limiteTotal;

    @Column(name = "fatura_atual", precision = 19, scale = 2)
    private BigDecimal faturaAtual;

    @Column(name = "valor_principal", precision = 19, scale = 2)
    private BigDecimal valorPrincipal;

    @Column(name = "taxa_juros_mensal", precision = 19, scale = 6)
    private BigDecimal taxaJurosMensal;

    private Integer parcelas;

    @Column(name = "parcelas_pagas")
    private Integer parcelasPagas;

    @Column(name = "nome_ativo", length = 120)
    private String nomeAtivo;

    @Column(name = "valor_inicial", precision = 19, scale = 2)
    private BigDecimal valorInicial;

    @Column(name = "taxa_rendimento_mensal", precision = 19, scale = 6)
    private BigDecimal taxaRendimentoMensal;

    @Column(name = "tipo_seguro", length = 120)
    private String tipoSeguro;

    @Column(name = "valor_mensal", precision = 19, scale = 2)
    private BigDecimal valorMensal;

    @Column(precision = 19, scale = 2)
    private BigDecimal cobertura;

    protected ProdutoBancarioJpaEntity() {
    }

    public static ProdutoBancarioJpaEntity paraCartao(
            UUID id, UUID clienteId, boolean ativo, String validadeCartao, BigDecimal limiteTotal, BigDecimal faturaAtual
    ) {
        ProdutoBancarioJpaEntity e = base(id, clienteId, TipoProduto.CARTAO_CREDITO, ativo);
        e.validadeCartao = validadeCartao;
        e.limiteTotal = limiteTotal;
        e.faturaAtual = faturaAtual;
        return e;
    }

    public static ProdutoBancarioJpaEntity paraEmprestimo(
            UUID id, UUID clienteId, boolean ativo, BigDecimal valorPrincipal, BigDecimal taxaJurosMensal,
            int parcelas, int parcelasPagas
    ) {
        ProdutoBancarioJpaEntity e = base(id, clienteId, TipoProduto.EMPRESTIMO, ativo);
        e.valorPrincipal = valorPrincipal;
        e.taxaJurosMensal = taxaJurosMensal;
        e.parcelas = parcelas;
        e.parcelasPagas = parcelasPagas;
        return e;
    }

    public static ProdutoBancarioJpaEntity paraInvestimento(
            UUID id, UUID clienteId, boolean ativo, String nomeAtivo, BigDecimal valorInicial, BigDecimal taxaRendimentoMensal
    ) {
        ProdutoBancarioJpaEntity e = base(id, clienteId, TipoProduto.INVESTIMENTO, ativo);
        e.nomeAtivo = nomeAtivo;
        e.valorInicial = valorInicial;
        e.taxaRendimentoMensal = taxaRendimentoMensal;
        return e;
    }

    public static ProdutoBancarioJpaEntity paraSeguro(
            UUID id, UUID clienteId, boolean ativo, String tipoSeguro, BigDecimal valorMensal, BigDecimal cobertura
    ) {
        ProdutoBancarioJpaEntity e = base(id, clienteId, TipoProduto.SEGURO, ativo);
        e.tipoSeguro = tipoSeguro;
        e.valorMensal = valorMensal;
        e.cobertura = cobertura;
        return e;
    }

    private static ProdutoBancarioJpaEntity base(UUID id, UUID clienteId, TipoProduto tipo, boolean ativo) {
        ProdutoBancarioJpaEntity e = new ProdutoBancarioJpaEntity();
        e.id = id;
        e.clienteId = clienteId;
        e.tipo = tipo;
        e.ativo = ativo;
        return e;
    }

    public UUID getId() {
        return id;
    }

    public UUID getClienteId() {
        return clienteId;
    }

    public TipoProduto getTipo() {
        return tipo;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public String getValidadeCartao() {
        return validadeCartao;
    }

    public BigDecimal getLimiteTotal() {
        return limiteTotal;
    }

    public BigDecimal getFaturaAtual() {
        return faturaAtual;
    }

    public BigDecimal getValorPrincipal() {
        return valorPrincipal;
    }

    public BigDecimal getTaxaJurosMensal() {
        return taxaJurosMensal;
    }

    public Integer getParcelas() {
        return parcelas;
    }

    public Integer getParcelasPagas() {
        return parcelasPagas;
    }

    public String getNomeAtivo() {
        return nomeAtivo;
    }

    public BigDecimal getValorInicial() {
        return valorInicial;
    }

    public BigDecimal getTaxaRendimentoMensal() {
        return taxaRendimentoMensal;
    }

    public String getTipoSeguro() {
        return tipoSeguro;
    }

    public BigDecimal getValorMensal() {
        return valorMensal;
    }

    public BigDecimal getCobertura() {
        return cobertura;
    }
}
