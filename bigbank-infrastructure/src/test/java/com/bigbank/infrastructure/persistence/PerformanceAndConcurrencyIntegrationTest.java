package com.bigbank.infrastructure.persistence;

import com.bigbank.application.dto.TransferirCommand;
import com.bigbank.application.usecase.GerenciarContaUseCase;
import com.bigbank.application.usecase.GerenciarProdutoUseCase;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.TipoTransacao;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.model.usuario.Gestor;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.Email;
import com.bigbank.infrastructure.InfrastructureTestConfiguration;
import com.bigbank.infrastructure.persistence.adapter.ClienteRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.ContaRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.GestorRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.ProdutoRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.TransacaoRepositoryAdapter;
import com.bigbank.infrastructure.transaction.SpringTransactionRunner;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = InfrastructureTestConfiguration.class,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:bigbank_perf_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.flyway.enabled=true",
                "spring.jpa.properties.hibernate.generate_statistics=true"
        }
)
@DisplayName("Performance, índices Flyway, transações e concorrência (H2 PostgreSQL Mode)")
class PerformanceAndConcurrencyIntegrationTest {

    private static final String FAKE_PASSWORD_HASH =
            "$2a$12$deterministicFakeHashForPerformanceAndConcurrencyTests";

    private static final AtomicInteger CPF_SEED = new AtomicInteger(100_000_000);

    @Autowired
    private ClienteRepositoryAdapter clienteRepository;
    @Autowired
    private GestorRepositoryAdapter gestorRepository;
    @Autowired
    private ContaRepositoryAdapter contaRepository;
    @Autowired
    private TransacaoRepositoryAdapter transacaoRepository;
    @Autowired
    private ProdutoRepositoryAdapter produtoRepository;
    @Autowired
    private SpringTransactionRunner transactionRunner;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private Clock clock;

    private Statistics statistics;
    private GerenciarContaUseCase gerenciarContaUseCase;
    private GerenciarProdutoUseCase gerenciarProdutoUseCase;

    @BeforeEach
    void setUp() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        gerenciarContaUseCase = new GerenciarContaUseCase(
                contaRepository,
                clienteRepository,
                transacaoRepository,
                transactionRunner,
                clock
        );
        gerenciarProdutoUseCase = new GerenciarProdutoUseCase(
                produtoRepository,
                clienteRepository,
                contaRepository,
                transactionRunner,
                clock
        );
    }

    @Test
    @DisplayName("deve executar migrations Flyway V1 e V2 com índices de performance esperados")
    void deveExecutarFlywayV1EV2ComIndicesDePerformance() {
        List<String> versoesAplicadas = jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = true AND version IS NOT NULL ORDER BY installed_rank",
                String.class
        );
        assertThat(versoesAplicadas).contains("1", "2");

        List<String> indicesExistentes = jdbcTemplate.queryForList(
                "SELECT LOWER(index_name) FROM INFORMATION_SCHEMA.INDEXES",
                String.class
        );
        Set<String> esperados = Set.of(
                "idx_clientes_ativo_nome",
                "idx_gestores_ativo_nome",
                "idx_contas_ativa_tipo",
                "idx_contas_cliente_ativa",
                "idx_produtos_ativo_tipo",
                "idx_produtos_cliente_ativo",
                "idx_transacoes_conta_tipo_data",
                "idx_transacoes_referencia",
                "idx_transacoes_ocorrida_em"
        );
        assertThat(indicesExistentes).containsAll(esperados);
    }

    @Test
    @DisplayName("deve inserir entidades e ledger de transações via persist sem SELECT prévio")
    void deveInserirEntidadesELedgerSemSelectPrevio() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        Gestor gestor = Gestor.criar("MAT-" + sufixo, "Gestor Perf", "gestor." + sufixo, FAKE_PASSWORD_HASH);
        Cliente cliente = novoCliente("Cliente Perf");

        transactionRunner.executeVoid(() -> {
            statistics.clear();
            gestorRepository.inserir(gestor);
            entityManager.flush();

            assertThat(statistics.getEntityLoadCount()).isZero();
            assertThat(statistics.getEntityFetchCount()).isZero();
            assertThat(statistics.getQueryExecutionCount()).isZero();
            assertThat(statistics.getEntityInsertCount()).isEqualTo(1);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        });

        transactionRunner.executeVoid(() -> {
            statistics.clear();
            clienteRepository.inserir(cliente);
            entityManager.flush();

            assertThat(statistics.getEntityLoadCount()).isZero();
            assertThat(statistics.getEntityFetchCount()).isZero();
            assertThat(statistics.getQueryExecutionCount()).isZero();
            assertThat(statistics.getEntityInsertCount()).isEqualTo(1);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        });

        long numeroConta = contaRepository.proximoNumeroConta();
        Instant agora = Instant.now(clock);
        ContaCorrente conta = ContaCorrente.abrir(
                numeroConta,
                cliente.getId(),
                Dinheiro.de("500.00"),
                Dinheiro.de("10.00"),
                agora
        );
        conta.depositar(Dinheiro.de("250.00"), agora.plusSeconds(1));
        int transacoesPendentes = conta.getTransacoesPendentes().size();
        assertThat(transacoesPendentes).isPositive();

        transactionRunner.executeVoid(() -> {
            statistics.clear();
            contaRepository.inserir(conta);
            entityManager.flush();

            assertThat(statistics.getEntityLoadCount()).isZero();
            assertThat(statistics.getEntityFetchCount()).isZero();
            assertThat(statistics.getQueryExecutionCount()).isZero();
            assertThat(statistics.getEntityInsertCount()).isEqualTo(1 + transacoesPendentes);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(1 + transacoesPendentes);
        });

        CartaoCredito cartao = CartaoCredito.contratar(
                cliente.getId(),
                YearMonth.now(clock).plusYears(4),
                Dinheiro.de("3000.00")
        );

        transactionRunner.executeVoid(() -> {
            statistics.clear();
            produtoRepository.inserir(cartao);
            entityManager.flush();

            assertThat(statistics.getEntityLoadCount()).isZero();
            assertThat(statistics.getEntityFetchCount()).isZero();
            assertThat(statistics.getQueryExecutionCount()).isZero();
            assertThat(statistics.getEntityInsertCount()).isEqualTo(1);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        });

        // Nova transação em conta já carregada: deve gerar apenas UPDATE na conta e INSERT no ledger, sem SELECT
        transactionRunner.executeVoid(() -> {
            Conta carregada = contaRepository.buscarPorNumero(numeroConta).orElseThrow();
            entityManager.flush();
            statistics.clear();

            carregada.depositar(Dinheiro.de("100.00"), Instant.now(clock));
            contaRepository.salvar(carregada);
            entityManager.flush();

            assertThat(statistics.getEntityLoadCount()).isZero();
            assertThat(statistics.getEntityFetchCount()).isZero();
            assertThat(statistics.getQueryExecutionCount()).isZero();
            assertThat(statistics.getEntityInsertCount()).isEqualTo(1);
            assertThat(statistics.getEntityUpdateCount()).isEqualTo(1);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
        });

        assertThat(transacaoRepository.listarPorConta(numeroConta, null, null, null))
                .hasSize(transacoesPendentes + 1);
    }

    @Test
    @DisplayName("deve abrir transação real em executeVoid e transação readOnly em executeReadOnly")
    void deveAbrirTransacaoRealEmExecuteVoidEExecuteReadOnly() {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();

        transactionRunner.executeVoid(() -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isFalse();
        });

        String resultado = transactionRunner.executeReadOnly(() -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isTrue();
            return "ok";
        });

        assertThat(resultado).isEqualTo("ok");
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
    }

    @Test
    @DisplayName("deve processar 20 transferências bidirecionais concorrentes sem deadlock e com saldo consistente")
    void deveProcessarTransferenciasConcorrentesSemDeadlockEComSaldoConsistente() throws InterruptedException {
        Cliente clienteA = clienteRepository.inserir(novoCliente("Titular A"));
        Cliente clienteB = clienteRepository.inserir(novoCliente("Titular B"));

        ContaCorrente contaA = gerenciarContaUseCase.abrirContaCorrente(
                clienteA.getId(), BigDecimal.ZERO, BigDecimal.ZERO
        );
        ContaCorrente contaB = gerenciarContaUseCase.abrirContaCorrente(
                clienteB.getId(), BigDecimal.ZERO, BigDecimal.ZERO
        );

        gerenciarContaUseCase.depositar(contaA.getNumeroConta(), new BigDecimal("1000.00"));
        gerenciarContaUseCase.depositar(contaB.getNumeroConta(), new BigDecimal("1000.00"));

        int pares = 10;
        int totalThreads = pares * 2;
        BigDecimal valorTransferencia = new BigDecimal("10.00");

        CountDownLatch pronto = new CountDownLatch(totalThreads);
        CountDownLatch largada = new CountDownLatch(1);
        CountDownLatch concluido = new CountDownLatch(totalThreads);
        List<Throwable> erros = Collections.synchronizedList(new ArrayList<>());

        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        try {
            for (int i = 0; i < totalThreads; i++) {
                final boolean aParaB = (i % 2 == 0);
                final int idx = i;
                executor.submit(() -> {
                    pronto.countDown();
                    try {
                        largada.await();
                        long origem = aParaB ? contaA.getNumeroConta() : contaB.getNumeroConta();
                        long destino = aParaB ? contaB.getNumeroConta() : contaA.getNumeroConta();
                        gerenciarContaUseCase.transferir(new TransferirCommand(
                                origem,
                                destino,
                                valorTransferencia,
                                "Transf concorrente #" + idx
                        ));
                    } catch (Throwable t) {
                        erros.add(t);
                    } finally {
                        concluido.countDown();
                    }
                });
            }

            assertThat(pronto.await(10, TimeUnit.SECONDS)).isTrue();
            largada.countDown();
            assertThat(concluido.await(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        assertThat(erros).isEmpty();

        Conta contaAFinal = gerenciarContaUseCase.buscarPorNumero(contaA.getNumeroConta());
        Conta contaBFinal = gerenciarContaUseCase.buscarPorNumero(contaB.getNumeroConta());
        assertThat(contaAFinal.getSaldo()).isEqualTo(Dinheiro.de("1000.00"));
        assertThat(contaBFinal.getSaldo()).isEqualTo(Dinheiro.de("1000.00"));

        List<Transacao> txsA = transacaoRepository.listarPorConta(contaA.getNumeroConta(), null, null, null);
        List<Transacao> txsB = transacaoRepository.listarPorConta(contaB.getNumeroConta(), null, null, null);

        long totalDebitos = countByTipo(txsA, TipoTransacao.TRANSFERENCIA_ENVIADA)
                + countByTipo(txsB, TipoTransacao.TRANSFERENCIA_ENVIADA);
        long totalCreditos = countByTipo(txsA, TipoTransacao.TRANSFERENCIA_RECEBIDA)
                + countByTipo(txsB, TipoTransacao.TRANSFERENCIA_RECEBIDA);

        assertThat(totalDebitos).isEqualTo(totalThreads);
        assertThat(totalCreditos).isEqualTo(totalThreads);
    }

    @Test
    @DisplayName("deve processar compras e pagamentos de fatura concorrentes sem deadlock ou lost update")
    void deveProcessarCompraEPagamentoDeFaturaConcorrentesSemDeadlockELostUpdate() throws InterruptedException {
        Cliente cliente = clienteRepository.inserir(novoCliente("Titular Cartao"));
        ContaCorrente conta = gerenciarContaUseCase.abrirContaCorrente(
                cliente.getId(), BigDecimal.ZERO, BigDecimal.ZERO
        );
        gerenciarContaUseCase.depositar(conta.getNumeroConta(), new BigDecimal("5000.00"));

        CartaoCredito cartao = gerenciarProdutoUseCase.contratarCartao(
                cliente.getId(),
                YearMonth.now(clock).plusYears(4),
                new BigDecimal("5000.00")
        );
        gerenciarProdutoUseCase.realizarCompraCartao(cartao.getId(), new BigDecimal("500.00"));

        int compras = 5;
        int pagamentos = 5;
        int totalThreads = compras + pagamentos;
        BigDecimal valorCompra = new BigDecimal("50.00");
        BigDecimal valorPagamento = new BigDecimal("40.00");

        CountDownLatch pronto = new CountDownLatch(totalThreads);
        CountDownLatch largada = new CountDownLatch(1);
        CountDownLatch concluido = new CountDownLatch(totalThreads);
        List<Throwable> erros = Collections.synchronizedList(new ArrayList<>());

        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        try {
            for (int i = 0; i < compras; i++) {
                executor.submit(() -> {
                    pronto.countDown();
                    try {
                        largada.await();
                        gerenciarProdutoUseCase.realizarCompraCartao(cartao.getId(), valorCompra);
                    } catch (Throwable t) {
                        erros.add(t);
                    } finally {
                        concluido.countDown();
                    }
                });
            }
            for (int i = 0; i < pagamentos; i++) {
                executor.submit(() -> {
                    pronto.countDown();
                    try {
                        largada.await();
                        gerenciarProdutoUseCase.pagarFaturaCartao(
                                cartao.getId(),
                                conta.getNumeroConta(),
                                valorPagamento
                        );
                    } catch (Throwable t) {
                        erros.add(t);
                    } finally {
                        concluido.countDown();
                    }
                });
            }

            assertThat(pronto.await(10, TimeUnit.SECONDS)).isTrue();
            largada.countDown();
            assertThat(concluido.await(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        assertThat(erros).isEmpty();

        CartaoCredito cartaoFinal = (CartaoCredito) gerenciarProdutoUseCase.buscarPorId(cartao.getId());
        Conta contaFinal = gerenciarContaUseCase.buscarPorNumero(conta.getNumeroConta());

        assertThat(cartaoFinal.getFaturaAtual()).isEqualTo(Dinheiro.de("550.00"));
        assertThat(contaFinal.getSaldo()).isEqualTo(Dinheiro.de("4800.00"));

        List<Transacao> pagamentosRegistrados = transacaoRepository.listarPorConta(
                conta.getNumeroConta(), null, null, TipoTransacao.PAGAMENTO_FATURA
        );
        assertThat(pagamentosRegistrados).hasSize(pagamentos);
    }

    private static long countByTipo(List<Transacao> transacoes, TipoTransacao tipo) {
        return transacoes.stream().filter(t -> t.tipo() == tipo).count();
    }

    private static Cliente novoCliente(String nome) {
        String cpf = gerarCpfValido(CPF_SEED.incrementAndGet());
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return Cliente.criar(
                nome,
                new Cpf(cpf),
                LocalDate.of(1990, 1, 15),
                "Rua Teste, 123",
                "(77) 99999-0000",
                new Email(sufixo + "@bigbank.com"),
                FAKE_PASSWORD_HASH
        );
    }

    private static String gerarCpfValido(int base9Digitos) {
        String base = String.format("%09d", base9Digitos);
        int d1 = calcularDigitoCpf(base, 10);
        int d2 = calcularDigitoCpf(base + d1, 11);
        return base + d1 + d2;
    }

    private static int calcularDigitoCpf(String digitos, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < digitos.length(); i++) {
            soma += (digitos.charAt(i) - '0') * (pesoInicial - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
