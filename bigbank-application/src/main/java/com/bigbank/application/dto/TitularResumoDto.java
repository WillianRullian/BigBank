package com.bigbank.application.dto;

import com.bigbank.domain.model.conta.TipoConta;

/**
 * Resumo mínimo de titularidade de conta para confirmação de transferência sem exposição de dados sensíveis.
 */
public record TitularResumoDto(
        long numeroConta,
        TipoConta tipo,
        boolean ativa,
        String nomeTitular,
        String cpfMascarado
) {
}
