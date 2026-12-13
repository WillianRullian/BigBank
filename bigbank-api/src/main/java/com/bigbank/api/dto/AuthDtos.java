package com.bigbank.api.dto;

import com.bigbank.application.dto.UsuarioAutenticado;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Identificador é obrigatório") String identificador,
            @NotBlank(message = "Senha é obrigatória") String senha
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
    }
}
