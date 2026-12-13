package com.bigbank.domain.model.produto;

import com.bigbank.domain.exception.LimiteExcedidoException;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Produtos Bancários (Cartão, Empréstimo, Investimento, Seguro)")
class ProdutosTest {

    private static final UUID CLIENTE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Test
    @DisplayName("TipoProduto deve expor os quatro produtos bancários")
    void deveExporTodosTiposProduto() {
        assertThat(TipoProduto.values()).containsExactlyInAnyOrder(
                TipoProduto.CARTAO_CREDITO,
                TipoProduto.EMPRESTIMO,
                TipoProduto.INVESTIMENTO,
                TipoProduto.SEGURO
        );
    }

    @Nested
    @DisplayName("CartaoCredito")
    class CartaoCreditoTests {

        private final YearMonth validade = YearMonth.of(2030, 12);

        @Test
        @DisplayName("deve contratar cartão ativo com fatura zerada e limite disponível igual ao total")
        void deveContratarCartaoAtivo() {
            CartaoCredito cartao = CartaoCredito.contratar(CLIENTE_ID, validade, Dinheiro.de("5000.00"));

            assertThat(cartao).isInstanceOf(ProdutoBancario.class);
            assertThat(cartao.getId()).isNotNull();
            assertThat(cartao.getClienteId()).isEqualTo(CLIENTE_ID);
            assertThat(cartao.getTipoProduto()).isEqualTo(TipoProduto.CARTAO_CREDITO);
            assertThat(cartao.getDescricao()).isNotBlank();
            assertThat(cartao.getValidade()).isEqualTo(validade);
            assertThat(cartao.getLimiteTotal()).isEqualTo(Dinheiro.de("5000.00"));
            assertThat(cartao.getFaturaAtual()).isEqualTo(Dinheiro.zero());
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.de("5000.00"));
            assertThat(cartao.isAtivo()).isTrue();
        }

        @Test
        @DisplayName("deve rejeitar parâmetros inválidos na contratação e reidratação do cartão")
        void deveRejeitarParametrosInvalidosNaContratacao() {
            assertThatThrownBy(() -> CartaoCredito.contratar(null, validade, Dinheiro.de("1000.00")))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> CartaoCredito.contratar(CLIENTE_ID, null, Dinheiro.de("1000.00")))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> CartaoCredito.contratar(CLIENTE_ID, validade, Dinheiro.zero()))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> CartaoCredito.contratar(CLIENTE_ID, validade, Dinheiro.de("-100.00")))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> new CartaoCredito(
                    UUID.randomUUID(), CLIENTE_ID, validade, Dinheiro.de("1000.00"), Dinheiro.de("-1.00"), true
            )).isInstanceOf(ValidacaoException.class);
        }

        @Test
        @DisplayName("deve realizar compra somando apenas na faturaAtual sem mutar limiteTotal")
        void deveRealizarCompraSemMutarLimiteTotal() {
            CartaoCredito cartao = CartaoCredito.contratar(CLIENTE_ID, validade, Dinheiro.de("1000.00"));

            cartao.realizarCompra(Dinheiro.de("350.00"));
            assertThat(cartao.getLimiteTotal()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(cartao.getFaturaAtual()).isEqualTo(Dinheiro.de("350.00"));
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.de("650.00"));

            // Compra exata do limite disponível deve ser aceita
            cartao.realizarCompra(Dinheiro.de("650.00"));
            assertThat(cartao.getLimiteTotal()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(cartao.getFaturaAtual()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.zero());

            // Qualquer centavo acima do disponível lança LimiteExcedidoException
            assertThatThrownBy(() -> cartao.realizarCompra(Dinheiro.de("0.01")))
                    .isInstanceOf(LimiteExcedidoException.class);
            assertThat(cartao.getFaturaAtual()).isEqualTo(Dinheiro.de("1000.00"));
        }

        @Test
        @DisplayName("deve rejeitar compra com valor inválido ou cartão inativo")
        void deveRejeitarCompraInvalidaOuCartaoInativo() {
            CartaoCredito ativo = CartaoCredito.contratar(CLIENTE_ID, validade, Dinheiro.de("1000.00"));
            assertThatThrownBy(() -> ativo.realizarCompra(Dinheiro.zero()))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> ativo.realizarCompra(Dinheiro.de("-10.00")))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> ativo.realizarCompra(null))
                    .isInstanceOf(ValidacaoException.class);

            CartaoCredito inativo = new CartaoCredito(
                    UUID.randomUUID(), CLIENTE_ID, validade, Dinheiro.de("1000.00"), Dinheiro.zero(), false
            );
            assertThatThrownBy(() -> inativo.realizarCompra(Dinheiro.de("50.00")))
                    .isInstanceOf(RegraNegocioException.class);
        }

        @Test
        @DisplayName("deve pagar fatura parcial e integral restaurando limite disponível")
        void devePagarFaturaERestaurarLimite() {
            CartaoCredito cartao = new CartaoCredito(
                    UUID.randomUUID(), CLIENTE_ID, validade, Dinheiro.de("2000.00"), Dinheiro.de("800.00"), true
            );

            cartao.pagarFatura(Dinheiro.de("300.00"));
            assertThat(cartao.getFaturaAtual()).isEqualTo(Dinheiro.de("500.00"));
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.de("1500.00"));
            assertThat(cartao.getLimiteTotal()).isEqualTo(Dinheiro.de("2000.00"));

            // Pagamento acima da fatura atual é rejeitado
            assertThatThrownBy(() -> cartao.pagarFatura(Dinheiro.de("500.01")))
                    .isInstanceOf(RegraNegocioException.class);
            assertThatThrownBy(() -> cartao.pagarFatura(Dinheiro.zero()))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> cartao.pagarFatura(Dinheiro.de("-1.00")))
                    .isInstanceOf(ValidacaoException.class);

            cartao.pagarFatura(Dinheiro.de("500.00"));
            assertThat(cartao.getFaturaAtual()).isEqualTo(Dinheiro.zero());
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.de("2000.00"));
        }

        @Test
        @DisplayName("deve alterar limite permitindo igualar à fatura atual e rejeitando abaixo da fatura ou não positivo")
        void deveAlterarLimiteComValidacoes() {
            CartaoCredito cartao = new CartaoCredito(
                    UUID.randomUUID(), CLIENTE_ID, validade, Dinheiro.de("2000.00"), Dinheiro.de("600.00"), true
            );

            assertThatThrownBy(() -> cartao.alterarLimite(Dinheiro.zero()))
                    .isInstanceOf(RegraNegocioException.class);
            assertThatThrownBy(() -> cartao.alterarLimite(Dinheiro.de("-100.00")))
                    .isInstanceOf(RegraNegocioException.class);
            assertThatThrownBy(() -> cartao.alterarLimite(Dinheiro.de("599.99")))
                    .isInstanceOf(RegraNegocioException.class);

            cartao.alterarLimite(Dinheiro.de("600.00"));
            assertThat(cartao.getLimiteTotal()).isEqualTo(Dinheiro.de("600.00"));
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.zero());

            cartao.alterarLimite(Dinheiro.de("3500.00"));
            assertThat(cartao.getLimiteTotal()).isEqualTo(Dinheiro.de("3500.00"));
            assertThat(cartao.getLimiteDisponivel()).isEqualTo(Dinheiro.de("2900.00"));

            // Cancelamento exige fatura zerada
            assertThatThrownBy(cartao::cancelar)
                    .isInstanceOf(RegraNegocioException.class);
            cartao.pagarFatura(Dinheiro.de("600.00"));
            cartao.cancelar();
            assertThat(cartao.isAtivo()).isFalse();
        }
    }

    @Nested
    @DisplayName("Emprestimo (Tabela Price)")
    class EmprestimoTests {

        @Test
        @DisplayName("deve calcular parcela exata da Tabela Price para 1000.00 a 5% em 12 meses igual a 112.83")
        void deveCalcularTabelaPriceExata() {
            Emprestimo emprestimo = Emprestimo.contratar(
                    CLIENTE_ID,
                    Dinheiro.de("1000.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("5")),
                    12
            );

            assertThat(emprestimo).isInstanceOf(ProdutoBancario.class);
            assertThat(emprestimo.getId()).isNotNull();
            assertThat(emprestimo.getClienteId()).isEqualTo(CLIENTE_ID);
            assertThat(emprestimo.getTipoProduto()).isEqualTo(TipoProduto.EMPRESTIMO);
            assertThat(emprestimo.getDescricao()).isNotBlank();
            assertThat(emprestimo.isAtivo()).isTrue();
            assertThat(emprestimo.getParcelasPagas()).isZero();

            Dinheiro parcela = emprestimo.calcularValorParcela();
            Dinheiro valorTotal = emprestimo.calcularValorTotal();
            Dinheiro totalJuros = emprestimo.calcularTotalJuros();

            assertThat(parcela).isEqualTo(Dinheiro.de("112.83"));
            assertThat(valorTotal).isEqualTo(Dinheiro.de("1353.96"));
            assertThat(totalJuros).isEqualTo(Dinheiro.de("353.96"));
        }

        @Test
        @DisplayName("deve calcular parcela corretamente quando taxa de juros for zero e para 1 parcela")
        void deveCalcularSemJurosEParaUmaParcela() {
            Emprestimo semJuros = Emprestimo.contratar(
                    CLIENTE_ID, Dinheiro.de("1200.00"), TaxaPercentual.zero(), 12
            );
            assertThat(semJuros.calcularValorParcela()).isEqualTo(Dinheiro.de("100.00"));
            assertThat(semJuros.calcularValorTotal()).isEqualTo(Dinheiro.de("1200.00"));
            assertThat(semJuros.calcularTotalJuros()).isEqualTo(Dinheiro.zero());

            Emprestimo umaParcela = Emprestimo.contratar(
                    CLIENTE_ID, Dinheiro.de("1000.00"), TaxaPercentual.dePercentual(new BigDecimal("5")), 1
            );
            assertThat(umaParcela.calcularValorParcela()).isEqualTo(Dinheiro.de("1050.00"));
            assertThat(umaParcela.calcularValorTotal()).isEqualTo(Dinheiro.de("1050.00"));
            assertThat(umaParcela.calcularTotalJuros()).isEqualTo(Dinheiro.de("50.00"));

            Emprestimo reidratado = new Emprestimo(
                    UUID.randomUUID(), CLIENTE_ID, Dinheiro.de("5000.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("2")), 360, 10, true
            );
            assertThat(reidratado.getParcelas()).isEqualTo(360);
            assertThat(reidratado.getParcelasPagas()).isEqualTo(10);
        }

        @Test
        @DisplayName("deve rejeitar quantidade de parcelas fora de 1..360 ou principal não positivo")
        void deveValidarParcelasEPrincipal() {
            TaxaPercentual taxa = TaxaPercentual.dePercentual(new BigDecimal("2"));

            assertThatThrownBy(() -> Emprestimo.contratar(CLIENTE_ID, Dinheiro.de("1000.00"), taxa, 0))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Emprestimo.contratar(CLIENTE_ID, Dinheiro.de("1000.00"), taxa, -1))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Emprestimo.contratar(CLIENTE_ID, Dinheiro.de("1000.00"), taxa, 361))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Emprestimo.contratar(CLIENTE_ID, Dinheiro.zero(), taxa, 12))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Emprestimo.contratar(CLIENTE_ID, Dinheiro.de("-500.00"), taxa, 12))
                    .isInstanceOf(ValidacaoException.class);
        }

        @Test
        @DisplayName("deve registrar pagamento de parcelas e quitar empréstimo ao concluir")
        void deveRegistrarPagamentoParcelasEQuitar() {
            Emprestimo emprestimo = Emprestimo.contratar(
                    CLIENTE_ID, Dinheiro.de("1000.00"), TaxaPercentual.dePercentual(new BigDecimal("5")), 2
            );

            emprestimo.registrarPagamentoParcela();
            assertThat(emprestimo.getParcelasPagas()).isEqualTo(1);
            assertThat(emprestimo.isAtivo()).isTrue();
            assertThatThrownBy(emprestimo::cancelar).isInstanceOf(RegraNegocioException.class);

            emprestimo.registrarPagamentoParcela();
            assertThat(emprestimo.getParcelasPagas()).isEqualTo(2);
            assertThat(emprestimo.isAtivo()).isFalse();

            assertThatThrownBy(emprestimo::registrarPagamentoParcela)
                    .isInstanceOf(RegraNegocioException.class);
        }
    }

    @Nested
    @DisplayName("Investimento")
    class InvestimentoTests {

        @Test
        @DisplayName("deve projetar juros compostos após N meses e retornar valor inicial para 0 meses")
        void deveProjetarJurosCompostos() {
            Investimento investimento = Investimento.contratar(
                    CLIENTE_ID,
                    "CDB Liquidez Diária",
                    Dinheiro.de("1000.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("1"))
            );

            assertThat(investimento).isInstanceOf(ProdutoBancario.class);
            assertThat(investimento.getId()).isNotNull();
            assertThat(investimento.getClienteId()).isEqualTo(CLIENTE_ID);
            assertThat(investimento.getTipoProduto()).isEqualTo(TipoProduto.INVESTIMENTO);
            assertThat(investimento.getDescricao()).isNotBlank();
            assertThat(investimento.getNomeAtivo()).isEqualTo("CDB Liquidez Diária");
            assertThat(investimento.getValorInicial()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(investimento.isAtivo()).isTrue();

            assertThat(investimento.projetarValorAposMeses(0)).isEqualTo(Dinheiro.de("1000.00"));
            // 1000.00 * (1.01)^12 = 1126.82503... -> HALF_EVEN = 1126.83
            assertThat(investimento.projetarValorAposMeses(12)).isEqualTo(Dinheiro.de("1126.83"));
        }

        @Test
        @DisplayName("deve rejeitar meses negativos e dados inválidos na contratação")
        void deveRejeitarMesesNegativosEDadosInvalidos() {
            Investimento investimento = new Investimento(
                    UUID.randomUUID(), CLIENTE_ID, "Tesouro Selic",
                    Dinheiro.de("500.00"), TaxaPercentual.zero(), true
            );

            assertThat(investimento.projetarValorAposMeses(12)).isEqualTo(Dinheiro.de("500.00"));
            assertThatThrownBy(() -> investimento.projetarValorAposMeses(-1))
                    .isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> Investimento.contratar(
                    CLIENTE_ID, " ", Dinheiro.de("500.00"), TaxaPercentual.zero()
            )).isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Investimento.contratar(
                    CLIENTE_ID, "CDB", Dinheiro.zero(), TaxaPercentual.zero()
            )).isInstanceOf(ValidacaoException.class);
        }
    }

    @Nested
    @DisplayName("Seguro")
    class SeguroTests {

        @Test
        @DisplayName("deve contratar seguro ativo e validar valor mensal e cobertura positivos")
        void deveContratarEValidarSeguro() {
            Seguro seguro = Seguro.contratar(
                    CLIENTE_ID, "Seguro de Vida", Dinheiro.de("89.90"), Dinheiro.de("150000.00")
            );

            assertThat(seguro).isInstanceOf(ProdutoBancario.class);
            assertThat(seguro.getId()).isNotNull();
            assertThat(seguro.getClienteId()).isEqualTo(CLIENTE_ID);
            assertThat(seguro.getTipoProduto()).isEqualTo(TipoProduto.SEGURO);
            assertThat(seguro.getDescricao()).isNotBlank();
            assertThat(seguro.getTipoSeguro()).isEqualTo("Seguro de Vida");
            assertThat(seguro.getValorMensal()).isEqualTo(Dinheiro.de("89.90"));
            assertThat(seguro.getCobertura()).isEqualTo(Dinheiro.de("150000.00"));
            assertThat(seguro.isAtivo()).isTrue();

            Seguro reidratado = new Seguro(
                    UUID.randomUUID(), CLIENTE_ID, "Seguro Residencial",
                    Dinheiro.de("45.00"), Dinheiro.de("80000.00"), false
            );
            assertThat(reidratado.isAtivo()).isFalse();

            assertThatThrownBy(() -> Seguro.contratar(
                    CLIENTE_ID, "", Dinheiro.de("50.00"), Dinheiro.de("10000.00")
            )).isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Seguro.contratar(
                    CLIENTE_ID, "Vida", Dinheiro.zero(), Dinheiro.de("10000.00")
            )).isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Seguro.contratar(
                    CLIENTE_ID, "Vida", Dinheiro.de("50.00"), Dinheiro.zero()
            )).isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> Seguro.contratar(
                    null, "Vida", Dinheiro.de("50.00"), Dinheiro.de("10000.00")
            )).isInstanceOf(ValidacaoException.class);
        }
    }
}
