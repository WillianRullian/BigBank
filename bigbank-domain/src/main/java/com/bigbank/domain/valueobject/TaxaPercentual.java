package com.bigbank.domain.valueobject;

import com.bigbank.domain.exception.ValidacaoException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Value Object imutável para taxas percentuais não negativas, armazenadas em forma decimal com escala 6 e {@link RoundingMode#HALF_EVEN}.
 */
public record TaxaPercentual(BigDecimal valorDecimal) {

    private static final int ESCALA_TAXA = 6;
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final TaxaPercentual ZERO = new TaxaPercentual(BigDecimal.ZERO);

    public TaxaPercentual {
        ValidacaoException.exigirNaoNulo(valorDecimal, "Taxa percentual");
        ValidacaoException.exigir(valorDecimal.compareTo(BigDecimal.ZERO) >= 0, "Taxa percentual não pode ser negativa.");
        valorDecimal = valorDecimal.setScale(ESCALA_TAXA, RoundingMode.HALF_EVEN);
    }

    public static TaxaPercentual zero() {
        return ZERO;
    }

    public static TaxaPercentual deDecimal(BigDecimal valorDecimal) {
        return new TaxaPercentual(valorDecimal);
    }

    public static TaxaPercentual dePercentual(BigDecimal percentual) {
        ValidacaoException.exigirNaoNulo(percentual, "Percentual");
        ValidacaoException.exigir(percentual.compareTo(BigDecimal.ZERO) >= 0, "Taxa percentual não pode ser negativa.");
        return new TaxaPercentual(percentual.divide(CEM, ESCALA_TAXA, RoundingMode.HALF_EVEN));
    }

    public boolean isZero() {
        return valorDecimal.compareTo(BigDecimal.ZERO) == 0;
    }
}
