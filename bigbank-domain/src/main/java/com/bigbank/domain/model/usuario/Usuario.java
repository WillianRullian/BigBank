package com.bigbank.domain.model.usuario;

import com.bigbank.domain.exception.ValidacaoException;

import java.util.UUID;

/**
 * Classe base selada para os usuários do domínio ({@link Cliente} e {@link Gestor}).
 */
public abstract sealed class Usuario permits Cliente, Gestor {

    private final UUID id;
    private String nome;
    private final String senhaHash;
    private boolean ativo;

    protected Usuario(UUID id, String nome, String senhaHash, boolean ativo) {
        this.id = ValidacaoException.exigirNaoNulo(id, "id");
        this.nome = ValidacaoException.exigirTextoObrigatorio(nome, "nome");
        this.senhaHash = ValidacaoException.exigirTextoObrigatorio(senhaHash, "senhaHash");
        this.ativo = ativo;
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public abstract PerfilAcesso getPerfil();

    public void ativar() {
        this.ativo = true;
    }

    public void desativar() {
        this.ativo = false;
    }

    protected void atualizarNome(String novoNome) {
        this.nome = novoNome;
    }
}
