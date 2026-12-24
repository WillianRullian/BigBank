package com.bigbank.application.dto;

import com.bigbank.application.exception.AcessoNegadoException;
import com.bigbank.domain.model.usuario.PerfilAcesso;

import java.util.Objects;
import java.util.UUID;

/**
 * Identidade e perfil do usuário autenticado utilizados para autorização dentro dos casos de uso.
 */
public record AtorAutenticado(UUID usuarioId, PerfilAcesso perfil) {

    public AtorAutenticado {
        Objects.requireNonNull(usuarioId, "usuarioId");
        Objects.requireNonNull(perfil, "perfil");
    }

    public boolean isGestor() {
        return perfil == PerfilAcesso.GESTOR;
    }

    public void exigirAcessoAoTitular(UUID titularId) {
        if (isGestor()) {
            return;
        }
        if (!usuarioId.equals(titularId)) {
            throw new AcessoNegadoException("Acesso negado ao recurso de outro titular.");
        }
    }
}
