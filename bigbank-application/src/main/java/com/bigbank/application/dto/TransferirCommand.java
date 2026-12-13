package com.bigbank.application.dto;

import java.math.BigDecimal;

public record TransferirCommand(
        long contaOrigem,
        long contaDestino,
        BigDecimal valor,
        String descricao
) {
}
