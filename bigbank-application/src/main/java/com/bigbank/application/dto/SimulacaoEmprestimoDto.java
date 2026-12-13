package com.bigbank.application.dto;

import java.math.BigDecimal;

public record SimulacaoEmprestimoDto(
        BigDecimal valorPrincipal,
        BigDecimal taxaJurosMensalPercentual,
        int parcelas,
        BigDecimal valorParcela,
        BigDecimal valorTotal,
        BigDecimal totalJuros
) {
}
