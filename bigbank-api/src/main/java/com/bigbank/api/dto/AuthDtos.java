package com.bigbank.api.dto;

import com.bigbank.application.dto.UsuarioAutenticado;
import com.bigbank.domain.model.usuario.Gestor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Identificador é obrigatório")
            @Size(max = 254, message = "Identificador deve ter no máximo 254 caracteres")
            String identificador,
            @NotBlank(message = "Senha é obrigatória")
            @Size(max = 128, message = "Senha deve ter no máximo 128 caracteres")
            String senha
    ) {
    }

    public record CriarGestorRequest(
            @NotBlank String matriculaFuncional,
            @NotBlank String nome,
            @NotBlank String login,
            @NotBlank String senha
    ) {
    }

    public record LoginResponse(
            String accessToken,
            String tokenType,
            Instant expiresAt,
            UsuarioAutenticado usuario
    ) {
    }

    public record GestorResponse(
            UUID id,
            String matriculaFuncional,
            String nome,
            String login,
            boolean ativo
    ) {
        public static GestorResponse from(Gestor g) {
            return new GestorResponse(g.getId(), g.getMatriculaFuncional(), g.getNome(), g.getLogin(), g.isAtivo());
        }
    }
}
