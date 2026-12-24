package com.bigbank.infrastructure.persistence.jpa.entity;

import com.bigbank.domain.model.conta.TipoTransacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transacoes")
public class TransacaoJpaEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "numero_conta", nullable = false)
    private long numeroConta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoTransacao tipo;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(name = "saldo_anterior", nullable = false, precision = 19, scale = 2)
    private BigDecimal saldoAnterior;

    @Column(name = "saldo_posterior", nullable = false, precision = 19, scale = 2)
    private BigDecimal saldoPosterior;

    @Column(nullable = false, length = 255)
    private String descricao;

    @Column(name = "referencia_transferencia_id")
    private UUID referenciaTransferenciaId;

    @Column(name = "ocorrida_em", nullable = false)
    private Instant ocorridaEm;

    @Transient
    private boolean novo = true;

    protected TransacaoJpaEntity() {
    }

    public TransacaoJpaEntity(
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
        this.id = id;
        this.numeroConta = numeroConta;
        this.tipo = tipo;
        this.valor = valor;
        this.saldoAnterior = saldoAnterior;
        this.saldoPosterior = saldoPosterior;
        this.descricao = descricao;
        this.referenciaTransferenciaId = referenciaTransferenciaId;
        this.ocorridaEm = ocorridaEm;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return novo;
    }

    @PostLoad
    @PostPersist
    void marcarPersistido() {
        this.novo = false;
    }

    public long getNumeroConta() {
        return numeroConta;
    }

    public TipoTransacao getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public BigDecimal getSaldoAnterior() {
        return saldoAnterior;
    }

    public BigDecimal getSaldoPosterior() {
        return saldoPosterior;
    }

    public String getDescricao() {
        return descricao;
    }

    public UUID getReferenciaTransferenciaId() {
        return referenciaTransferenciaId;
    }

    public Instant getOcorridaEm() {
        return ocorridaEm;
    }
}
