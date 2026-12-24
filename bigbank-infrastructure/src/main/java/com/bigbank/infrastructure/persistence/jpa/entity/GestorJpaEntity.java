package com.bigbank.infrastructure.persistence.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "gestores")
public class GestorJpaEntity {

    @Id
    private UUID id;

    @Column(name = "matricula_funcional", nullable = false, unique = true, length = 40)
    private String matriculaFuncional;

    @Column(nullable = false, length = 150)
    private String nome;

    @Column(nullable = false, unique = true, length = 80)
    private String login;

    @Column(name = "senha_hash", nullable = false, length = 255)
    private String senhaHash;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected GestorJpaEntity() {
    }

    public GestorJpaEntity(
            UUID id,
            String matriculaFuncional,
            String nome,
            String login,
            String senhaHash,
            boolean ativo,
            Instant criadoEm
    ) {
        this.id = id;
        this.matriculaFuncional = matriculaFuncional;
        this.nome = nome;
        this.login = login;
        this.senhaHash = senhaHash;
        this.ativo = ativo;
        this.criadoEm = criadoEm;
    }

    public void atualizarDados(
            String matriculaFuncional,
            String nome,
            String login,
            String senhaHash,
            boolean ativo
    ) {
        this.matriculaFuncional = matriculaFuncional;
        this.nome = nome;
        this.login = login;
        this.senhaHash = senhaHash;
        this.ativo = ativo;
    }

    public UUID getId() {
        return id;
    }

    public String getMatriculaFuncional() {
        return matriculaFuncional;
    }

    public String getNome() {
        return nome;
    }

    public String getLogin() {
        return login;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
