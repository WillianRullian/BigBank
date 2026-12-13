package com.bigbank.domain.valueobject;

import com.bigbank.domain.exception.ValidacaoException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Value Object monetário imutável com escala fixa de 2 casas decimais e arredondamento bancário ({@link RoundingMode#HALF_EVEN}).
 */
public record Dinheiro(BigDecimal valor) implements Comparable<Dinheiro> {

    private static final int ESCALA_MONETARIA = 2;
    private static final Dinheiro ZERO = new Dinheiro(BigDecimal.ZERO);

    public Dinheiro {
        ValidacaoException.exigirNaoNulo(valor, "Valor monetário");
        valor = valor.setScale(ESCALA_MONETARIA, RoundingMode.HALF_EVEN);
    }

    public static Dinheiro zero() {
        return ZERO;
    }

    public static Dinheiro de(BigDecimal valor) {
        return new Dinheiro(valor);
    }

    public static Dinheiro de(String valor) {
        String texto = ValidacaoException.exigirTextoObrigatorio(valor, "Valor monetário");
        try {
            return new Dinheiro(new BigDecimal(texto));
        } catch (NumberFormatException e) {
            throw new ValidacaoException("Valor monetário inválido: " + valor, e);
        }
    }

    public Dinheiro somar(Dinheiro outro) {
        ValidacaoException.exigirNaoNulo(outro, "Parcela da soma");
        return new Dinheiro(this.valor.add(outro.valor));
    }

    public Dinheiro subtrair(Dinheiro outro) {
        ValidacaoException.exigirNaoNulo(outro, "Subtraendo");
        return new Dinheiro(this.valor.subtract(outro.valor));
    }

    public Dinheiro multiplicar(BigDecimal fator) {
        ValidacaoException.exigirNaoNulo(fator, "Fator de multiplicação");
        return new Dinheiro(this.valor.multiply(fator));
    }

    public boolean isZero() {
        return valor.compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isPositivo() {
        return valor.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isNegativo() {
        return valor.compareTo(BigDecimal.ZERO) < 0;
    }

    public boolean isMaiorQue(Dinheiro outro) {
        ValidacaoException.exigirNaoNulo(outro, "Valor de comparação");
        return this.valor.compareTo(outro.valor) > 0;
    }

    public boolean isMenorOuIgual(Dinheiro outro) {
        ValidacaoException.exigirNaoNulo(outro, "Valor de comparação");
        return this.valor.compareTo(outro.valor) <= 0;
    }

    public Dinheiro exigirPositivo(String nomeCampo) {
        ValidacaoException.exigir(isPositivo(), nomeCampo + " deve ser maior que zero.");
        return this;
    }

    public Dinheiro exigirNaoNegativo(String nomeCampo) {
        ValidacaoException.exigir(!isNegativo(), nomeCampo + " não pode ser negativo.");
        return this;
    }

    @Override
    public int compareTo(Dinheiro outro) {
        ValidacaoException.exigirNaoNulo(outro, "Valor de comparação");
        return this.valor.compareTo(outro.valor);
    }
}
