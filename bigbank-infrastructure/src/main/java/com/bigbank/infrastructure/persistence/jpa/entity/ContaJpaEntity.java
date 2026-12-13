package com.bigbank.infrastructure.persistence.jpa.entity;

import com.bigbank.domain.model.conta.TipoConta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "contas")
public class ContaJpaEntity {

    @Id
    private UUID id;

    @Column(name = "numero_conta", nullable = false, unique = true)
    private long numeroConta;

    @Column(name = "cliente_id", nullable = false)
    private UUID clienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoConta tipo;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldo;

    @Column(name = "limite_cheque_especial", precision = 19, scale = 2)
    private BigDecimal limiteChequeEspecial;

    @Column(name = "taxa_manutencao_mensal", precision = 19, scale = 2)
    private BigDecimal taxaManutencaoMensal;

    @Column(name = "taxa_rendimento_mensal", precision = 19, scale = 6)
    private BigDecimal taxaRendimentoMensal;

    @Column(name = "dia_rendimento")
    private Integer diaRendimento;

    @Column(name = "data_ultimo_rendimento")
    private LocalDate dataUltimoRendimento;

    @Column(nullable = false)
    private boolean ativa;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected ContaJpaEntity() {
    }

    public ContaJpaEntity(
            UUID id,
            long numeroConta,
            UUID clienteId,
            TipoConta tipo,
            BigDecimal saldo,
            BigDecimal limiteChequeEspecial,
            BigDecimal taxaManutencaoMensal,
            BigDecimal taxaRendimentoMensal,
            Integer diaRendimento,
            LocalDate dataUltimoRendimento,
            boolean ativa,
            Instant criadaEm
    ) {
        this.id = id;
        this.numeroConta = numeroConta;
        this.clienteId = clienteId;
        this.tipo = tipo;
        this.saldo = saldo;
        this.limiteChequeEspecial = limiteChequeEspecial;
        this.taxaManutencaoMensal = taxaManutencaoMensal;
        this.taxaRendimentoMensal = taxaRendimentoMensal;
        this.diaRendimento = diaRendimento;
        this.dataUltimoRendimento = dataUltimoRendimento;
        this.ativa = ativa;
        this.criadaEm = criadaEm;
    }

    public UUID getId() {
        return id;
    }

    public long getNumeroConta() {
        return numeroConta;
    }

    public UUID getClienteId() {
        return clienteId;
    }

    public TipoConta getTipo() {
        return tipo;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public BigDecimal getLimiteChequeEspecial() {
        return limiteChequeEspecial;
    }

    public BigDecimal getTaxaManutencaoMensal() {
        return taxaManutencaoMensal;
    }

    public BigDecimal getTaxaRendimentoMensal() {
        return taxaRendimentoMensal;
    }

    public Integer getDiaRendimento() {
        return diaRendimento;
    }

    public LocalDate getDataUltimoRendimento() {
        return dataUltimoRendimento;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
