package com.bigbank.domain.valueobject;

import com.bigbank.domain.exception.DomainException;
import com.bigbank.domain.exception.ValidacaoException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Value Objects de Domínio")
class ValueObjectsTest {

    @Nested
    @DisplayName("Cpf")
    class CpfTests {

        @Test
        @DisplayName("deve aceitar CPF válido sem formatação e formatar corretamente")
        void deveAceitarCpfValidoSemFormatacao() {
            Cpf cpf = new Cpf("52998224725");

            assertThat(cpf.valor()).isEqualTo("52998224725");
            assertThat(cpf.formatado()).isEqualTo("529.982.247-25");
        }

        @Test
        @DisplayName("deve remover caracteres não numéricos e igualar ao CPF limpo")
        void deveRemoverCaracteresNaoNumericos() {
            Cpf cpfFormatado = new Cpf("529.982.247-25");
            Cpf cpfLimpo = new Cpf("52998224725");

            assertThat(cpfFormatado.valor()).isEqualTo("52998224725");
            assertThat(cpfFormatado.formatado()).isEqualTo("529.982.247-25");
            assertThat(cpfFormatado).isEqualTo(cpfLimpo);
            assertThat(cpfFormatado.hashCode()).isEqualTo(cpfLimpo.hashCode());
        }

        @Test
        @DisplayName("deve aceitar CPF válido quando dígito verificador for zero (resto < 2)")
        void deveAceitarCpfComDigitoVerificadorZero() {
            Cpf cpf = new Cpf("123.456.789-09");

            assertThat(cpf.valor()).isEqualTo("12345678909");
            assertThat(cpf.formatado()).isEqualTo("123.456.789-09");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {
                "   ",
                "abc.def.ghi-jk",
                "1234567890",
                "123456789012",
                "00000000000",
                "11111111111",
                "22222222222",
                "99999999999",
                "111.111.111-11",
                "52998224735",
                "52998224726",
                "12345678919"
        })
        @DisplayName("deve rejeitar CPF nulo, vazio, com tamanho inválido, dígitos repetidos ou DV inválido")
        void deveRejeitarCpfInvalido(String entrada) {
            assertThatThrownBy(() -> new Cpf(entrada))
                    .isInstanceOf(ValidacaoException.class)
                    .isInstanceOf(DomainException.class);
        }
    }

    @Nested
    @DisplayName("Email")
    class EmailTests {

        @Test
        @DisplayName("deve normalizar email com trim e lowercase")
        void deveNormalizarTrimELowercase() {
            Email email = new Email("  Cliente.Vip+BigBank@Exemplo.COM.BR  ");
            Email outro = new Email("cliente.vip+bigbank@exemplo.com.br");

            assertThat(email.valor()).isEqualTo("cliente.vip+bigbank@exemplo.com.br");
            assertThat(email).isEqualTo(outro);
            assertThat(email.hashCode()).isEqualTo(outro.hashCode());
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {
                "   ",
                "sem-arroba.com",
                "usuario@",
                "@dominio.com",
                "usuario@dominio",
                "usuario@dominio.",
                "usuario@.com",
                "usuario nome@dominio.com",
                "usuario@@dominio.com"
        })
        @DisplayName("deve rejeitar email nulo, vazio ou em formato inválido")
        void deveRejeitarEmailInvalido(String entrada) {
            assertThatThrownBy(() -> new Email(entrada))
                    .isInstanceOf(ValidacaoException.class)
                    .isInstanceOf(DomainException.class);
        }
    }

    @Nested
    @DisplayName("Dinheiro")
    class DinheiroTests {

        @Test
        @DisplayName("deve normalizar escala para 2 casas com HALF_EVEN nas fábricas e construtor")
        void deveNormalizarEscalaHalfEven() {
            Dinheiro parBaixo = Dinheiro.de(new BigDecimal("2.005"));
            Dinheiro parCima = Dinheiro.de(new BigDecimal("2.015"));
            Dinheiro inteiro = Dinheiro.de("100");
            Dinheiro zero = Dinheiro.zero();

            assertThat(parBaixo.valor()).isEqualByComparingTo("2.00");
            assertThat(parBaixo.valor().scale()).isEqualTo(2);
            assertThat(parCima.valor()).isEqualByComparingTo("2.02");
            assertThat(inteiro).isEqualTo(new Dinheiro(new BigDecimal("100.00")));
            assertThat(zero.valor()).isEqualByComparingTo("0.00");
            assertThat(zero.isZero()).isTrue();
            assertThat(zero.isPositivo()).isFalse();
            assertThat(zero.isNegativo()).isFalse();
        }

        @Test
        @DisplayName("deve rejeitar valor nulo ou string numérica inválida")
        void deveRejeitarNuloOuStringInvalida() {
            assertThatThrownBy(() -> new Dinheiro(null))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Dinheiro.de((BigDecimal) null))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Dinheiro.de((String) null))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Dinheiro.de(""))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Dinheiro.de("abc"))
                    .isInstanceOf(ValidacaoException.class);
        }

        @Test
        @DisplayName("deve executar operações aritméticas e comparações mantendo imutabilidade e escala 2")
        void deveExecutarOperacoesAritmeticasEComparacoes() {
            Dinheiro cem = Dinheiro.de("100.00");
            Dinheiro trinta = Dinheiro.de("30.00");

            assertThat(cem.somar(trinta)).isEqualTo(Dinheiro.de("130.00"));
            assertThat(cem.subtrair(trinta)).isEqualTo(Dinheiro.de("70.00"));
            assertThat(trinta.subtrair(cem)).isEqualTo(Dinheiro.de("-70.00"));
            assertThat(trinta.subtrair(cem).isNegativo()).isTrue();

            Dinheiro multiplicado = Dinheiro.de("10.05").multiplicar(new BigDecimal("0.5"));
            assertThat(multiplicado).isEqualTo(Dinheiro.de("5.02"));
            assertThat(multiplicado.valor().scale()).isEqualTo(2);

            assertThat(cem.isPositivo()).isTrue();
            assertThat(cem.isMaiorQue(trinta)).isTrue();
            assertThat(cem.isMaiorQue(cem)).isFalse();
            assertThat(trinta.isMenorOuIgual(cem)).isTrue();
            assertThat(cem.isMenorOuIgual(cem)).isTrue();
            assertThat(cem.isMenorOuIgual(trinta)).isFalse();
        }

        @Test
        @DisplayName("deve validar exigirPositivo e exigirNaoNegativo nos limites")
        void deveValidarExigirPositivoENaoNegativo() {
            Dinheiro positivo = Dinheiro.de("0.01");
            Dinheiro zero = Dinheiro.zero();
            Dinheiro negativo = Dinheiro.de("-0.01");

            assertThat(positivo.exigirPositivo("valor")).isEqualTo(positivo);
            assertThat(positivo.exigirNaoNegativo("valor")).isEqualTo(positivo);
            assertThat(zero.exigirNaoNegativo("valor")).isEqualTo(zero);

            assertThatThrownBy(() -> zero.exigirPositivo("valor"))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> negativo.exigirPositivo("valor"))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> negativo.exigirNaoNegativo("valor"))
                    .isInstanceOf(ValidacaoException.class);
        }
    }

    @Nested
    @DisplayName("TaxaPercentual")
    class TaxaPercentualTests {

        @Test
        @DisplayName("deve converter percentual para decimal com escala 6 HALF_EVEN e suportar zero")
        void deveConverterPercentualParaDecimalComEscala6() {
            TaxaPercentual cincoPorCento = TaxaPercentual.dePercentual(new BigDecimal("5"));
            TaxaPercentual meioPorCento = TaxaPercentual.dePercentual(new BigDecimal("0.5"));
            TaxaPercentual arredondada = TaxaPercentual.deDecimal(new BigDecimal("0.0123455"));
            TaxaPercentual zero = TaxaPercentual.zero();

            assertThat(cincoPorCento.valorDecimal()).isEqualByComparingTo("0.050000");
            assertThat(cincoPorCento.valorDecimal().scale()).isEqualTo(6);
            assertThat(meioPorCento.valorDecimal()).isEqualByComparingTo("0.005000");
            assertThat(arredondada.valorDecimal()).isEqualByComparingTo("0.012346");
            assertThat(zero.valorDecimal()).isEqualByComparingTo("0.000000");
            assertThat(zero.valorDecimal().scale()).isEqualTo(6);
        }

        @Test
        @DisplayName("deve rejeitar taxa nula ou negativa")
        void deveRejeitarTaxaNulaOuNegativa() {
            assertThatThrownBy(() -> new TaxaPercentual(null))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> TaxaPercentual.deDecimal(null))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> TaxaPercentual.dePercentual(null))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> TaxaPercentual.deDecimal(new BigDecimal("-0.000001")))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> TaxaPercentual.dePercentual(new BigDecimal("-0.1")))
                    .isInstanceOf(ValidacaoException.class);
        }
    }
}
