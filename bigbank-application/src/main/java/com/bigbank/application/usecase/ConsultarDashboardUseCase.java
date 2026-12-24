package com.bigbank.application.usecase;

import com.bigbank.application.dto.AtorAutenticado;
import com.bigbank.application.dto.ResumoClienteDto;
import com.bigbank.application.dto.ResumoGestorDto;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.DashboardQueryPort;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.ProdutoBancario;
import com.bigbank.domain.model.usuario.Cliente;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso para consulta consolidada dos painéis de cliente e gestor.
 */
public class ConsultarDashboardUseCase {

    private static final int LIMITE_ULTIMAS_TRANSACOES = 5;
    private static final Duration JANELA_RESUMO_GESTOR = Duration.ofHours(24);
    private static final int ESCALA_MONETARIA = 2;

    private final ClienteRepository clienteRepository;
    private final ContaRepository contaRepository;
    private final ProdutoRepository produtoRepository;
    private final DashboardQueryPort dashboardQueryPort;
    private final TransactionRunner transactionRunner;
    private final Clock clock;

    public ConsultarDashboardUseCase(
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            ProdutoRepository produtoRepository,
            DashboardQueryPort dashboardQueryPort,
            TransactionRunner transactionRunner,
            Clock clock
    ) {
        this.clienteRepository = Objects.requireNonNull(clienteRepository, "clienteRepository");
        this.contaRepository = Objects.requireNonNull(contaRepository, "contaRepository");
        this.produtoRepository = Objects.requireNonNull(produtoRepository, "produtoRepository");
        this.dashboardQueryPort = Objects.requireNonNull(dashboardQueryPort, "dashboardQueryPort");
        this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ResumoClienteDto consultarDashboardCliente(UUID clienteId, AtorAutenticado ator) {
        ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        ValidacaoException.exigirNaoNulo(ator, "ator");
        return transactionRunner.executeReadOnly(() -> {
            ator.exigirAcessoAoTitular(clienteId);
            Cliente cliente = clienteRepository.buscarPorId(clienteId)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado: " + clienteId));
            List<Conta> contas = contaRepository.listarPorCliente(clienteId);
            List<ProdutoBancario> produtos = produtoRepository.listarPorCliente(clienteId);
            List<Long> numerosConta = contas.stream().map(Conta::getNumeroConta).toList();
            List<Transacao> ultimasTransacoes = dashboardQueryPort.listarUltimasTransacoesCliente(
                    numerosConta,
                    LIMITE_ULTIMAS_TRANSACOES
            );

            int quantidadeContasAtivas = 0;
            BigDecimal saldoTotalContas = zeroMonetario();
            for (Conta conta : contas) {
                if (conta.isAtiva()) {
                    quantidadeContasAtivas++;
                    saldoTotalContas = saldoTotalContas.add(conta.getSaldo().valor());
                }
            }

            int quantidadeProdutosAtivos = 0;
            BigDecimal faturaTotalCartoes = zeroMonetario();
            BigDecimal limiteDisponivelTotalCartoes = zeroMonetario();
            for (ProdutoBancario produto : produtos) {
                if (produto.isAtivo()) {
                    quantidadeProdutosAtivos++;
                    if (produto instanceof CartaoCredito cartao) {
                        faturaTotalCartoes = faturaTotalCartoes.add(cartao.getFaturaAtual().valor());
                        limiteDisponivelTotalCartoes = limiteDisponivelTotalCartoes.add(
                                cartao.getLimiteDisponivel().valor()
                        );
                    }
                }
            }

            return new ResumoClienteDto(
                    cliente,
                    escalar(saldoTotalContas),
                    quantidadeContasAtivas,
                    escalar(faturaTotalCartoes),
                    escalar(limiteDisponivelTotalCartoes),
                    quantidadeProdutosAtivos,
                    contas,
                    produtos,
                    ultimasTransacoes
            );
        });
    }

    public ResumoGestorDto consultarDashboardGestor() {
        return transactionRunner.executeReadOnly(() -> {
            Instant desde = Instant.now(clock).minus(JANELA_RESUMO_GESTOR);
            return dashboardQueryPort.consultarResumoGestor(desde);
        });
    }

    private static BigDecimal zeroMonetario() {
        return BigDecimal.ZERO.setScale(ESCALA_MONETARIA, RoundingMode.HALF_EVEN);
    }

    private static BigDecimal escalar(BigDecimal valor) {
        return valor.setScale(ESCALA_MONETARIA, RoundingMode.HALF_EVEN);
    }
}
