package com.bigbank.application.dto;

public record AtualizarClienteCommand(
        String nome,
        String endereco,
        String telefone,
        String email
) {
}
