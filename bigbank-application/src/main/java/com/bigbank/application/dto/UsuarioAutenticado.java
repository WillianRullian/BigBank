package com.bigbank.application.dto;

import com.bigbank.domain.model.usuario.PerfilAcesso;

import java.util.UUID;

public record UsuarioAutenticado(
        UUID id,
        String identificador,
        String nome,
        PerfilAcesso perfil
) {
}
