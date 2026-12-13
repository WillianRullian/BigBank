package com.bigbank.api.dto;

import com.bigbank.domain.model.usuario.Cliente;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public final class ClienteDtos {

    private ClienteDtos() {
    }

    public record CadastrarClienteRequest(
            @NotBlank String nome,
            @NotBlank String cpf,
            @NotNull LocalDate dataNascimento,
            @NotBlank String endereco,
            @NotBlank String telefone,
            @NotBlank @Email String email,
            @NotBlank String senha
    ) {
    }

    public record AtualizarClienteRequest(
            @NotBlank String nome,
            @NotBlank String endereco,
            @NotBlank String telefone,
            @NotBlank @Email String email
    ) {
    }

    public record ClienteResponse(
            UUID id,
            String nome,
            String cpfFormatado,
            LocalDate dataNascimento,
            String endereco,
            String telefone,
            String email,
            boolean ativo
    ) {
        public static ClienteResponse from(Cliente cliente) {
            return new ClienteResponse(
                    cliente.getId(),
                    cliente.getNome(),
                    cliente.getCpf().formatado(),
                    cliente.getDataNascimento(),
                    cliente.getEndereco(),
                    cliente.getTelefone(),
                    cliente.getEmail().valor(),
                    cliente.isAtivo()
            );
        }
    }
}
