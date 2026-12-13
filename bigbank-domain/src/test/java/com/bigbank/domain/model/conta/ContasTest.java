package com.bigbank.domain.model.conta;

import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.SaldoInsuficienteException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Contas Bancárias e Ledger de Transações")
class ContasTest {

    private static final UUID CLIENTE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OUTRO_CLIENTE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final Instant T0 = Instant.parse("2026-04-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-04-01T11:00:00Z");
    private static final Instant T2 = Instant.parse("2026-04-01T12:00:00Z");
    private static final Instant T3 = Instant.parse("2026-04-01T13:00:00Z");

    private static void assertLedgerReconciliado(Conta conta, Dinheiro saldoInicial) {
        List<Transacao> transacoes = conta.getTransacoesPendentes();
        Dinheiro cursor = saldoInicial;

        for (Transacao tx : transacoes) {
            assertThat(tx.id()).isNotNull();
            assertThat(tx.numeroConta()).isEqualTo(conta.getNumeroConta());
            assertThat(tx.descricao()).isNotBlank();
            assertThat(tx.ocorridaEm()).isNotNull();
            assertThat(tx.saldoAnterior()).isEqualTo(cursor);

            cursor = switch (tx.tipo()) {
                case DEPOSITO, RENDIMENTO, TRANSFERENCIA_RECEBIDA -> cursor.somar(tx.valor());
                case SAQUE, TAXA_SAQUE, TAXA_MANUTENCAO, TRANSFERENCIA_ENVIADA, PAGAMENTO_FATURA ->
                        cursor.subtrair(tx.valor());
            };

            assertThat(tx.saldoPosterior()).isEqualTo(cursor);
        }

        assertThat(conta.getSaldo()).isEqualTo(cursor);
    }

    @Nested
    @DisplayName("ContaCorrente")
    class ContaCorrenteTests {

        @Test
        @DisplayName("deve abrir conta corrente ativa com saldo zero e tipo correto")
        void deveAbrirContaCorrenteComSaldoZero() {
            ContaCorrente conta = ContaCorrente.abrir(
                    1001L, CLIENTE_ID, Dinheiro.de("500.00"), Dinheiro.de("25.00"), T0
            );

            assertThat(conta.getId()).isNotNull();
            assertThat(conta.getNumeroConta()).isEqualTo(1001L);
            assertThat(conta.getClienteId()).isEqualTo(CLIENTE_ID);
            assertThat(conta.getTipo()).isEqualTo(TipoConta.CONTA_CORRENTE);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.zero());
            assertThat(conta.getLimiteChequeEspecial()).isEqualTo(Dinheiro.de("500.00"));
            assertThat(conta.getTaxaManutencaoMensal()).isEqualTo(Dinheiro.de("25.00"));
            assertThat(conta.saldoDisponivelParaSaque()).isEqualTo(Dinheiro.de("500.00"));
            assertThat(conta.isAtiva()).isTrue();
            assertThat(conta.getCriadaEm()).isEqualTo(T0);
            assertThat(conta.getTransacoesPendentes()).isEmpty();
        }

        @Test
        @DisplayName("deve rejeitar parâmetros inválidos na abertura da conta corrente")
        void deveRejeitarParametrosInvalidosNaAbertura() {
            assertThatThrownBy(() -> ContaCorrente.abrir(
                    1001L, null, Dinheiro.de("500.00"), Dinheiro.de("25.00"), T0
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> ContaCorrente.abrir(
                    1001L, CLIENTE_ID, Dinheiro.de("-1.00"), Dinheiro.de("25.00"), T0
            )).isInstanceOf(ValidacaoException.class);

            assertThatThrownBy(() -> ContaCorrente.abrir(
                    1001L, CLIENTE_ID, Dinheiro.de("500.00"), Dinheiro.de("-0.01"), T0
            )).isInstanceOf(ValidacaoException.class);
        }

        @Test
        @DisplayName("deve depositar valor positivo e rejeitar depósito inválido ou em conta inativa")
        void deveDepositarEValidarRegras() {
            ContaCorrente conta = ContaCorrente.abrir(
                    1001L, CLIENTE_ID, Dinheiro.de("500.00"), Dinheiro.de("20.00"), T0
            );

            conta.depositar(Dinheiro.de("1000.00"), T1);

            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(conta.getTransacoesPendentes()).hasSize(1);
            Transacao tx = conta.getTransacoesPendentes().getFirst();
            assertThat(tx.tipo()).isEqualTo(TipoTransacao.DEPOSITO);
            assertThat(tx.valor()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(tx.saldoAnterior()).isEqualTo(Dinheiro.zero());
            assertThat(tx.saldoPosterior()).isEqualTo(Dinheiro.de("1000.00"));
            assertThat(tx.referenciaTransferenciaId()).isNull();

            assertThatThrownBy(() -> conta.depositar(Dinheiro.zero(), T2))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> conta.depositar(Dinheiro.de("-10.00"), T2))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> conta.depositar(null, T2))
                    .isInstanceOf(ValidacaoException.class);

            ContaCorrente inativa = new ContaCorrente(
                    UUID.randomUUID(), 1002L, CLIENTE_ID, Dinheiro.de("100.00"),
                    Dinheiro.zero(), Dinheiro.zero(), false, T0
            );
            assertThatThrownBy(() -> inativa.depositar(Dinheiro.de("50.00"), T1))
                    .isInstanceOf(RegraNegocioException.class);
        }

        @Test
        @DisplayName("deve cobrar taxa de saque de 0.2% permitindo uso de cheque especial até o limite")
        void deveSacarComTaxaEChequeEspecial() {
            ContaCorrente conta = new ContaCorrente(
                    UUID.randomUUID(), 1001L, CLIENTE_ID, Dinheiro.de("100.00"),
                    Dinheiro.de("500.00"), Dinheiro.de("20.00"), true, T0
            );

            // Tentativa de sacar exatamente o disponível (600.00) deve falhar porque 600.00 + 1.20 > 600.00
            assertThatThrownBy(() -> conta.sacar(Dinheiro.de("600.00"), T1))
                    .isInstanceOf(SaldoInsuficienteException.class);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("100.00"));
            assertThat(conta.getTransacoesPendentes()).isEmpty();

            // Saque de 500.00: taxa = 1.00, total debitado = 501.00, saldo final = -401.00
            conta.sacar(Dinheiro.de("500.00"), T1);

            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("-401.00"));
            assertThat(conta.saldoDisponivelParaSaque()).isEqualTo(Dinheiro.de("99.00"));
            assertThat(conta.getTransacoesPendentes())
                    .extracting(Transacao::tipo, Transacao::valor)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(TipoTransacao.SAQUE, Dinheiro.de("500.00")),
                            org.assertj.core.groups.Tuple.tuple(TipoTransacao.TAXA_SAQUE, Dinheiro.de("1.00"))
                    );
            assertLedgerReconciliado(conta, Dinheiro.de("100.00"));
        }

        @Test
        @DisplayName("deve aplicar arredondamento HALF_EVEN na taxa de saque de 0.2%")
        void deveArredondarTaxaSaqueHalfEven() {
            ContaCorrente conta = new ContaCorrente(
                    UUID.randomUUID(), 1001L, CLIENTE_ID, Dinheiro.de("100.00"),
                    Dinheiro.zero(), Dinheiro.zero(), true, T0
            );

            // 7.50 * 0.002 = 0.015 -> HALF_EVEN = 0.02 -> total = 7.52
            conta.sacar(Dinheiro.de("7.50"), T1);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("92.48"));

            // 2.50 * 0.002 = 0.005 -> HALF_EVEN = 0.00 -> total = 2.50
            conta.sacar(Dinheiro.de("2.50"), T2);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("89.98"));

            assertLedgerReconciliado(conta, Dinheiro.de("100.00"));
        }

        @Test
        @DisplayName("deve aplicar taxa de manutenção respeitando limite do cheque especial")
        void deveAplicarTaxaManutencaoRespeitandoChequeEspecial() {
            ContaCorrente conta = new ContaCorrente(
                    UUID.randomUUID(), 1001L, CLIENTE_ID, Dinheiro.de("10.00"),
                    Dinheiro.de("50.00"), Dinheiro.de("30.00"), true, T0
            );

            conta.aplicarTaxaManutencao(T1);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("-20.00"));
            assertThat(conta.saldoDisponivelParaSaque()).isEqualTo(Dinheiro.de("30.00"));
            assertThat(conta.getTransacoesPendentes())
                    .extracting(Transacao::tipo, Transacao::valor)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(TipoTransacao.TAXA_MANUTENCAO, Dinheiro.de("30.00"))
                    );

            // Nova cobrança de 30.00 exige 30.00 <= 30.00 (limite exato permitido!) -> saldo = -50.00
            conta.aplicarTaxaManutencao(T2);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("-50.00"));
            assertThat(conta.saldoDisponivelParaSaque()).isEqualTo(Dinheiro.zero());

            // Terceira cobrança excede limite -> SaldoInsuficienteException
            assertThatThrownBy(() -> conta.aplicarTaxaManutencao(T3))
                    .isInstanceOf(SaldoInsuficienteException.class);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("-50.00"));
            assertLedgerReconciliado(conta, Dinheiro.de("10.00"));
        }

        @Test
        @DisplayName("deve rejeitar saque ou taxa de manutenção em conta inativa")
        void deveRejeitarOperacoesEmContaInativa() {
            ContaCorrente inativa = new ContaCorrente(
                    UUID.randomUUID(), 1001L, CLIENTE_ID, Dinheiro.de("500.00"),
                    Dinheiro.de("200.00"), Dinheiro.de("20.00"), false, T0
            );

            assertThatThrownBy(() -> inativa.sacar(Dinheiro.de("10.00"), T1))
                    .isInstanceOf(RegraNegocioException.class);
            assertThatThrownBy(() -> inativa.aplicarTaxaManutencao(T1))
                    .isInstanceOf(RegraNegocioException.class);
        }
    }

    @Nested
    @DisplayName("ContaPoupanca")
    class ContaPoupancaTests {

        @Test
        @DisplayName("deve validar dia de rendimento entre 1 e 28 inclusivo")
        void deveValidarDiaRendimento() {
            TaxaPercentual taxa = TaxaPercentual.dePercentual(new BigDecimal("0.5"));

            ContaPoupanca diaMinimo = ContaPoupanca.abrir(2001L, CLIENTE_ID, taxa, 1, T0);
            ContaPoupanca diaMaximo = ContaPoupanca.abrir(2002L, CLIENTE_ID, taxa, 28, T0);

            assertThat(diaMinimo.getTipo()).isEqualTo(TipoConta.CONTA_POUPANCA);
            assertThat(diaMinimo.getDiaRendimento()).isEqualTo(1);
            assertThat(diaMaximo.getDiaRendimento()).isEqualTo(28);
            assertThat(diaMinimo.getTaxaRendimentoMensal()).isEqualTo(taxa);
            assertThat(diaMinimo.getDataUltimoRendimento()).isNull();

            assertThatThrownBy(() -> ContaPoupanca.abrir(2003L, CLIENTE_ID, taxa, 0, T0))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> ContaPoupanca.abrir(2004L, CLIENTE_ID, taxa, -5, T0))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> ContaPoupanca.abrir(2005L, CLIENTE_ID, taxa, 29, T0))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> ContaPoupanca.abrir(2006L, null, taxa, 15, T0))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> ContaPoupanca.abrir(2007L, CLIENTE_ID, null, 15, T0))
                    .isInstanceOf(ValidacaoException.class);
        }

        @Test
        @DisplayName("não deve permitir saque acima do saldo considerando a taxa de 0.2%")
        void naoDevePermitirSaldoNegativoNaPoupanca() {
            ContaPoupanca poupanca = new ContaPoupanca(
                    UUID.randomUUID(), 2001L, CLIENTE_ID, Dinheiro.de("100.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("0.5")), 15, null, true, T0
            );

            assertThat(poupanca.saldoDisponivelParaSaque()).isEqualTo(Dinheiro.de("100.00"));

            // Sacar 100.00 exigiria 100.20 -> SaldoInsuficienteException
            assertThatThrownBy(() -> poupanca.sacar(Dinheiro.de("100.00"), T1))
                    .isInstanceOf(SaldoInsuficienteException.class);
            assertThat(poupanca.getSaldo()).isEqualTo(Dinheiro.de("100.00"));
        }

        @Test
        @DisplayName("deve aplicar rendimento apenas no dia correto e no máximo uma vez por mês")
        void deveAplicarRendimentoComIdempotenciaMensal() {
            ContaPoupanca poupanca = new ContaPoupanca(
                    UUID.randomUUID(), 2001L, CLIENTE_ID, Dinheiro.de("1000.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("0.5")), 15, null, true, T0
            );

            // Dia errado -> RegraNegocioException
            assertThatThrownBy(() -> poupanca.aplicarRendimento(LocalDate.of(2026, 4, 14), T1))
                    .isInstanceOf(RegraNegocioException.class);

            // Dia certo (15/04/2026): 1000.00 * 0.005 = 5.00
            Dinheiro rendimentoAbril = poupanca.aplicarRendimento(LocalDate.of(2026, 4, 15), T1);
            assertThat(rendimentoAbril).isEqualTo(Dinheiro.de("5.00"));
            assertThat(poupanca.getSaldo()).isEqualTo(Dinheiro.de("1005.00"));
            assertThat(poupanca.getDataUltimoRendimento()).isEqualTo(LocalDate.of(2026, 4, 15));

            // Segunda tentativa no mesmo mês -> RegraNegocioException
            assertThatThrownBy(() -> poupanca.aplicarRendimento(LocalDate.of(2026, 4, 15), T2))
                    .isInstanceOf(RegraNegocioException.class);

            // Mês seguinte (15/05/2026): 1005.00 * 0.005 = 5.025 -> HALF_EVEN = 5.02
            Dinheiro rendimentoMaio = poupanca.aplicarRendimento(LocalDate.of(2026, 5, 15), T3);
            assertThat(rendimentoMaio).isEqualTo(Dinheiro.de("5.02"));
            assertThat(poupanca.getSaldo()).isEqualTo(Dinheiro.de("1010.02"));
            assertThat(poupanca.getTransacoesPendentes())
                    .extracting(Transacao::tipo, Transacao::valor)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(TipoTransacao.RENDIMENTO, Dinheiro.de("5.00")),
                            org.assertj.core.groups.Tuple.tuple(TipoTransacao.RENDIMENTO, Dinheiro.de("5.02"))
                    );
            assertLedgerReconciliado(poupanca, Dinheiro.de("1000.00"));
        }

        @Test
        @DisplayName("deve rejeitar rendimento quando já houve rendimento no mesmo YearMonth em dia anterior")
        void deveRejeitarRendimentoSeJaAplicadoNoMesmoAnoMes() {
            ContaPoupanca poupanca = new ContaPoupanca(
                    UUID.randomUUID(), 2001L, CLIENTE_ID, Dinheiro.de("1000.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("0.5")), 15,
                    LocalDate.of(2026, 4, 1), true, T0
            );

            assertThatThrownBy(() -> poupanca.aplicarRendimento(LocalDate.of(2026, 4, 15), T1))
                    .isInstanceOf(RegraNegocioException.class);
        }

        @Test
        @DisplayName("deve retornar zero sem emitir transação quando saldo for zero")
        void deveRetornarZeroSemTransacaoParaSaldoZero() {
            ContaPoupanca poupanca = ContaPoupanca.abrir(
                    2001L, CLIENTE_ID, TaxaPercentual.dePercentual(new BigDecimal("0.5")), 15, T0
            );

            Dinheiro rendimento = poupanca.aplicarRendimento(LocalDate.of(2026, 4, 15), T1);

            assertThat(rendimento).isEqualTo(Dinheiro.zero());
            assertThat(poupanca.getSaldo()).isEqualTo(Dinheiro.zero());
            assertThat(poupanca.getTransacoesPendentes()).isEmpty();
        }

        @Test
        @DisplayName("deve rejeitar aplicação de rendimento em poupança inativa")
        void deveRejeitarRendimentoEmPoupancaInativa() {
            ContaPoupanca inativa = new ContaPoupanca(
                    UUID.randomUUID(), 2001L, CLIENTE_ID, Dinheiro.de("1000.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("0.5")), 15, null, false, T0
            );

            assertThatThrownBy(() -> inativa.aplicarRendimento(LocalDate.of(2026, 4, 15), T1))
                    .isInstanceOf(RegraNegocioException.class);
        }
    }

    @Nested
    @DisplayName("Transferências, Imutabilidade e Reconciliação Completa do Ledger")
    class TransferenciasELedgerTests {

        @Test
        @DisplayName("deve realizar transferência com taxa zero conservando a soma dos saldos")
        void deveRealizarTransferenciaComTaxaZero() {
            ContaCorrente origem = new ContaCorrente(
                    UUID.randomUUID(), 1001L, CLIENTE_ID, Dinheiro.de("500.00"),
                    Dinheiro.de("100.00"), Dinheiro.zero(), true, T0
            );
            ContaPoupanca destino = new ContaPoupanca(
                    UUID.randomUUID(), 2001L, OUTRO_CLIENTE_ID, Dinheiro.de("200.00"),
                    TaxaPercentual.dePercentual(new BigDecimal("0.5")), 10, null, true, T0
            );
            UUID transferenciaId = UUID.randomUUID();

            origem.debitarTransferencia(Dinheiro.de("550.00"), transferenciaId, "PIX para poupança", T1);
            destino.creditarTransferencia(Dinheiro.de("550.00"), transferenciaId, "PIX recebido", T1);

            assertThat(origem.getSaldo()).isEqualTo(Dinheiro.de("-50.00"));
            assertThat(destino.getSaldo()).isEqualTo(Dinheiro.de("750.00"));
            assertThat(origem.getSaldo().somar(destino.getSaldo())).isEqualTo(Dinheiro.de("700.00"));

            Transacao txEnvio = origem.getTransacoesPendentes().getFirst();
            assertThat(txEnvio.tipo()).isEqualTo(TipoTransacao.TRANSFERENCIA_ENVIADA);
            assertThat(txEnvio.valor()).isEqualTo(Dinheiro.de("550.00"));
            assertThat(txEnvio.referenciaTransferenciaId()).isEqualTo(transferenciaId);

            Transacao txRecebimento = destino.getTransacoesPendentes().getFirst();
            assertThat(txRecebimento.tipo()).isEqualTo(TipoTransacao.TRANSFERENCIA_RECEBIDA);
            assertThat(txRecebimento.valor()).isEqualTo(Dinheiro.de("550.00"));
            assertThat(txRecebimento.referenciaTransferenciaId()).isEqualTo(transferenciaId);

            assertLedgerReconciliado(origem, Dinheiro.de("500.00"));
            assertLedgerReconciliado(destino, Dinheiro.de("200.00"));
        }

        @Test
        @DisplayName("deve rejeitar transferência com saldo insuficiente, valor inválido ou conta inativa")
        void deveRejeitarTransferenciaInvalida() {
            ContaCorrente origem = new ContaCorrente(
                    UUID.randomUUID(), 1001L, CLIENTE_ID, Dinheiro.de("100.00"),
                    Dinheiro.de("50.00"), Dinheiro.zero(), true, T0
            );
            ContaCorrente inativa = new ContaCorrente(
                    UUID.randomUUID(), 1002L, OUTRO_CLIENTE_ID, Dinheiro.de("100.00"),
                    Dinheiro.zero(), Dinheiro.zero(), false, T0
            );
            UUID txId = UUID.randomUUID();

            assertThatThrownBy(() -> origem.debitarTransferencia(Dinheiro.de("150.01"), txId, "Excede limite", T1))
                    .isInstanceOf(SaldoInsuficienteException.class);
            assertThatThrownBy(() -> origem.debitarTransferencia(Dinheiro.zero(), txId, "Zero", T1))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> origem.creditarTransferencia(Dinheiro.de("-10.00"), txId, "Negativo", T1))
                    .isInstanceOf(ValidacaoException.class);
            assertThatThrownBy(() -> inativa.debitarTransferencia(Dinheiro.de("10.00"), txId, "Inativa", T1))
                    .isInstanceOf(RegraNegocioException.class);
            assertThatThrownBy(() -> inativa.creditarTransferencia(Dinheiro.de("10.00"), txId, "Inativa", T1))
                    .isInstanceOf(RegraNegocioException.class);

            assertThat(origem.getSaldo()).isEqualTo(Dinheiro.de("100.00"));
            assertThat(origem.getTransacoesPendentes()).isEmpty();
        }

        @Test
        @DisplayName("deve expor lista imutável de transações pendentes e limpar após persistência sem alterar saldo")
        void deveExporListaImutavelELimparTransacoesPendentes() {
            ContaCorrente conta = ContaCorrente.abrir(
                    1001L, CLIENTE_ID, Dinheiro.de("200.00"), Dinheiro.de("15.00"), T0
            );
            UUID transferenciaId = UUID.randomUUID();

            conta.depositar(Dinheiro.de("1000.00"), T1);
            conta.sacar(Dinheiro.de("100.00"), T1); // -100.20
            conta.creditarTransferencia(Dinheiro.de("250.00"), transferenciaId, "TED recebida", T2);
            conta.debitarTransferencia(Dinheiro.de("50.00"), UUID.randomUUID(), "PIX enviado", T2);
            conta.aplicarTaxaManutencao(T3); // -15.00

            // Saldo esperado: 0 + 1000 - 100 - 0.20 + 250 - 50 - 15 = 1084.80
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("1084.80"));
            assertLedgerReconciliado(conta, Dinheiro.zero());

            List<Transacao> pendentes = conta.getTransacoesPendentes();
            assertThat(pendentes).hasSize(6);
            assertThatThrownBy(pendentes::clear).isInstanceOf(UnsupportedOperationException.class);

            conta.limparTransacoesPendentes();
            assertThat(conta.getTransacoesPendentes()).isEmpty();
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.de("1084.80"));
        }

        @Test
        @DisplayName("deve debitar pagamento de fatura e só permitir encerramento com saldo zerado")
        void deveDebitarPagamentoFaturaEEncerrarContaComSaldoZero() {
            ContaCorrente conta = ContaCorrente.abrir(
                    1001L, CLIENTE_ID, Dinheiro.de("100.00"), Dinheiro.zero(), T0
            );
            conta.depositar(Dinheiro.de("500.00"), T1);
            UUID cartaoId = UUID.randomUUID();

            conta.debitarPagamentoFatura(Dinheiro.de("500.00"), cartaoId, "Pagamento fatura cartão", T2);
            assertThat(conta.getSaldo()).isEqualTo(Dinheiro.zero());
            assertThat(conta.getTransacoesPendentes().getLast().tipo()).isEqualTo(TipoTransacao.PAGAMENTO_FATURA);
            assertThat(conta.getTransacoesPendentes().getLast().referenciaTransferenciaId()).isEqualTo(cartaoId);
            assertLedgerReconciliado(conta, Dinheiro.zero());

            conta.desativar();
            assertThat(conta.isAtiva()).isFalse();

            ContaCorrente comSaldo = new ContaCorrente(
                    UUID.randomUUID(), 1002L, CLIENTE_ID, Dinheiro.de("10.00"),
                    Dinheiro.zero(), Dinheiro.zero(), true, T0
            );
            assertThatThrownBy(comSaldo::desativar)
                    .isInstanceOf(RegraNegocioException.class);
        }
    }
}
