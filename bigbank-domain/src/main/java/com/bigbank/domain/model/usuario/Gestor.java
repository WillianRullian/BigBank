package com.bigbank.domain.model.usuario;

import com.bigbank.domain.exception.ValidacaoException;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Entidade de domínio que representa um gestor de agência, identificado unicamente pelo login normalizado.
 */
public final class Gestor extends Usuario {

    private final String matriculaFuncional;
    private final String login;

    public Gestor(
            UUID id,
            String matriculaFuncional,
            String nome,
            String login,
            String senhaHash,
            boolean ativo
    ) {
        super(id, nome, senhaHash, ativo);
        this.matriculaFuncional = ValidacaoException.exigirTextoObrigatorio(matriculaFuncional, "matriculaFuncional");
        this.login = ValidacaoException.exigirTextoObrigatorio(login, "login").toLowerCase(Locale.ROOT);
    }

    public static Gestor criar(String matriculaFuncional, String nome, String login, String senhaHash) {
        return new Gestor(UUID.randomUUID(), matriculaFuncional, nome, login, senhaHash, true);
    }

    public String getMatriculaFuncional() {
        return matriculaFuncional;
    }

    public String getLogin() {
        return login;
    }

    @Override
    public PerfilAcesso getPerfil() {
        return PerfilAcesso.GESTOR;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Gestor outro)) {
            return false;
        }
        return Objects.equals(login, outro.login);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(login);
    }
}
