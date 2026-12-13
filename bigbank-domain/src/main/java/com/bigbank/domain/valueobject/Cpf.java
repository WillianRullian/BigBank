package com.bigbank.domain.valueobject;

import com.bigbank.domain.exception.ValidacaoException;

/**
 * Value Object imutável para Cadastro de Pessoa Física (CPF), normalizado para 11 dígitos.
 */
public record Cpf(String valor) {

    public Cpf {
        ValidacaoException.exigirNaoNulo(valor, "CPF");
        String digitos = valor.replaceAll("\\D", "");
        ValidacaoException.exigir(digitos.length() == 11, "CPF deve conter exatamente 11 dígitos.");
        ValidacaoException.exigir(!todosDigitosIguais(digitos), "CPF não pode conter todos os dígitos iguais.");
        ValidacaoException.exigir(digitosVerificadoresValidos(digitos), "CPF possui dígitos verificadores inválidos.");
        valor = digitos;
    }

    /**
     * Retorna o CPF no formato padrão {@code 000.000.000-00}.
     */
    public String formatado() {
        return valor.substring(0, 3) + "."
                + valor.substring(3, 6) + "."
                + valor.substring(6, 9) + "-"
                + valor.substring(9, 11);
    }

    private static boolean todosDigitosIguais(String digitos) {
        char primeiro = digitos.charAt(0);
        for (int i = 1; i < digitos.length(); i++) {
            if (digitos.charAt(i) != primeiro) {
                return false;
            }
        }
        return true;
    }

    private static boolean digitosVerificadoresValidos(String digitos) {
        int dv1 = calcularDigitoVerificador(digitos, 9, 10);
        int dv2 = calcularDigitoVerificador(digitos, 10, 11);
        return (digitos.charAt(9) - '0') == dv1 && (digitos.charAt(10) - '0') == dv2;
    }

    // Módulo 11: pesos decrescentes de pesoInicial até 2; resto < 2 resulta em dígito 0.
    private static int calcularDigitoVerificador(String digitos, int quantidadeBase, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < quantidadeBase; i++) {
            soma += (digitos.charAt(i) - '0') * (pesoInicial - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
