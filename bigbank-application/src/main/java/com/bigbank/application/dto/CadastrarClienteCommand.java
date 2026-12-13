package com.bigbank.application.dto;

import java.time.LocalDate;

public record CadastrarClienteCommand(
        String nome,
        String cpf,
        LocalDate dataNascimento,
        String endereco,
        String telefone,
        String email,
        String senha
) {
}
