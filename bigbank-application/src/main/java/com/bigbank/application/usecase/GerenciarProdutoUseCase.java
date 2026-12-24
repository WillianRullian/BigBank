package com.bigbank.application.usecase;

import com.bigbank.application.dto.AtorAutenticado;
import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.dto.SimulacaoEmprestimoDto;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.Emprestimo;
import com.bigbank.domain.model.produto.Investimento;
import com.bigbank.domain.model.produto.ProdutoBancario;
import com.bigbank.domain.model.produto.Seguro;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso para contratação, operação, simulação e cancelamento de produtos bancários.
 */
public class GerenciarProdutoUseCase {

    private final ProdutoRepository produtoRepository;
    private final ClienteRepository clienteRepository;
    private final ContaRepository contaRepository;
    private final TransactionRunner transactionRunner;
    private final Clock clock;

    public GerenciarProdutoUseCase(
            ProdutoRepository produtoRepository,
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            TransactionRunner transactionRunner,
            Clock clock
    ) {
        this.produtoRepository = Objects.requireNonNull(produtoRepository, "produtoRepository");
        this.clienteRepository = Objects.requireNonNull(clienteRepository, "clienteRepository");
        this.contaRepository = Objects.requireNonNull(contaRepository, "contaRepository");
        this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public CartaoCredito contratarCartao(UUID clienteId, YearMonth validade, BigDecimal limiteTotal) {
        return transactionRunner.execute(() -> {
            exigirClienteAtivo(clienteId);
            CartaoCredito cartao = CartaoCredito.contratar(clienteId, validade, Dinheiro.de(limiteTotal));
            return (CartaoCredito) produtoRepository.inserir(cartao);
        });
    }

    public CartaoCredito realizarCompraCartao(UUID cartaoId, BigDecimal valor) {
        return realizarCompraCartao(cartaoId, valor, null);
    }

    public CartaoCredito realizarCompraCartao(UUID cartaoId, BigDecimal valor, AtorAutenticado ator) {
        return transactionRunner.execute(() -> {
            CartaoCredito cartao = buscarProdutoTipado(cartaoId, CartaoCredito.class);
            if (ator != null) {
                ator.exigirAcessoAoTitular(cartao.getClienteId());
            }
            cartao.realizarCompra(Dinheiro.de(valor));
            return (CartaoCredito) produtoRepository.salvar(cartao);
        });
    }

    public CartaoCredito pagarFaturaCartao(UUID cartaoId, long numeroContaPagamento, BigDecimal valor) {
        return pagarFaturaCartao(cartaoId, numeroContaPagamento, valor, null);
    }

    public CartaoCredito pagarFaturaCartao(
            UUID cartaoId,
            long numeroContaPagamento,
            BigDecimal valor,
            AtorAutenticado ator
    ) {
        Dinheiro valorPagamento = Dinheiro.de(valor);
        return transactionRunner.execute(() -> {
            // Ordem global de locks: Conta antes de ProdutoBancario para evitar deadlocks
            Conta conta = contaRepository.buscarPorNumero(numeroContaPagamento)
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Conta não encontrada: " + numeroContaPagamento
                    ));
            if (ator != null) {
                ator.exigirAcessoAoTitular(conta.getClienteId());
            }
            CartaoCredito cartao = buscarProdutoTipado(cartaoId, CartaoCredito.class);

            if (ator != null) {
                ator.exigirAcessoAoTitular(cartao.getClienteId());
            }

            if (!conta.getClienteId().equals(cartao.getClienteId())) {
                throw new RegraNegocioException(
                        "Conta pagadora deve pertencer ao mesmo titular do cartão de crédito."
                );
            }
            if (valorPagamento.exigirPositivo("valor").isMaiorQue(cartao.getFaturaAtual())) {
                throw new RegraNegocioException(
                        "Pagamento excede o valor da fatura atual (" + cartao.getFaturaAtual().valor() + ")."
                );
            }

            conta.debitarPagamentoFatura(
                    valorPagamento,
                    cartao.getId(),
                    "Pagamento de fatura do cartão",
                    Instant.now(clock)
            );
            cartao.pagarFatura(valorPagamento);

            contaRepository.salvar(conta);
            return (CartaoCredito) produtoRepository.salvar(cartao);
        });
    }

    public CartaoCredito alterarLimiteCartao(UUID cartaoId, BigDecimal novoLimite) {
        return transactionRunner.execute(() -> {
            CartaoCredito cartao = buscarProdutoTipado(cartaoId, CartaoCredito.class);
            cartao.alterarLimite(Dinheiro.de(novoLimite));
            return (CartaoCredito) produtoRepository.salvar(cartao);
        });
    }

    public Emprestimo contratarEmprestimo(
            UUID clienteId,
            BigDecimal valorPrincipal,
            BigDecimal taxaJurosMensalPercentual,
            int parcelas
    ) {
        return transactionRunner.execute(() -> {
            exigirClienteAtivo(clienteId);
            Emprestimo emprestimo = Emprestimo.contratar(
                    clienteId,
                    Dinheiro.de(valorPrincipal),
                    TaxaPercentual.dePercentual(taxaJurosMensalPercentual),
                    parcelas
            );
            return (Emprestimo) produtoRepository.inserir(emprestimo);
        });
    }

    public SimulacaoEmprestimoDto simularEmprestimo(
            BigDecimal valorPrincipal,
            BigDecimal taxaJurosMensalPercentual,
            int parcelas
    ) {
        Emprestimo simulacao = Emprestimo.contratar(
                UUID.randomUUID(),
                Dinheiro.de(valorPrincipal),
                TaxaPercentual.dePercentual(taxaJurosMensalPercentual),
                parcelas
        );
        return new SimulacaoEmprestimoDto(
                simulacao.getValorPrincipal().valor(),
                ValidacaoException.exigirNaoNulo(taxaJurosMensalPercentual, "taxaJurosMensalPercentual"),
                simulacao.getParcelas(),
                simulacao.calcularValorParcela().valor(),
                simulacao.calcularValorTotal().valor(),
                simulacao.calcularTotalJuros().valor()
        );
    }

    public Emprestimo pagarParcelaEmprestimo(UUID emprestimoId) {
        return pagarParcelaEmprestimo(emprestimoId, null);
    }

    public Emprestimo pagarParcelaEmprestimo(UUID emprestimoId, AtorAutenticado ator) {
        return transactionRunner.execute(() -> {
            Emprestimo emprestimo = buscarProdutoTipado(emprestimoId, Emprestimo.class);
            if (ator != null) {
                ator.exigirAcessoAoTitular(emprestimo.getClienteId());
            }
            emprestimo.registrarPagamentoParcela();
            return (Emprestimo) produtoRepository.salvar(emprestimo);
        });
    }

    public Investimento contratarInvestimento(
            UUID clienteId,
            String nomeAtivo,
            BigDecimal valorInicial,
            BigDecimal rendimentoMensalPercentual
    ) {
        return transactionRunner.execute(() -> {
            exigirClienteAtivo(clienteId);
            Investimento investimento = Investimento.contratar(
                    clienteId,
                    nomeAtivo,
                    Dinheiro.de(valorInicial),
                    TaxaPercentual.dePercentual(rendimentoMensalPercentual)
            );
            return (Investimento) produtoRepository.inserir(investimento);
        });
    }

    public Dinheiro projetarInvestimento(UUID investimentoId, int meses) {
        return projetarInvestimento(investimentoId, meses, null);
    }

    public Dinheiro projetarInvestimento(UUID investimentoId, int meses, AtorAutenticado ator) {
        Investimento investimento = buscarProdutoTipado(investimentoId, Investimento.class);
        if (ator != null) {
            ator.exigirAcessoAoTitular(investimento.getClienteId());
        }
        return investimento.projetarValorAposMeses(meses);
    }

    public Seguro contratarSeguro(
            UUID clienteId,
            String tipoSeguro,
            BigDecimal valorMensal,
            BigDecimal cobertura
    ) {
        return transactionRunner.execute(() -> {
            exigirClienteAtivo(clienteId);
            Seguro seguro = Seguro.contratar(
                    clienteId,
                    tipoSeguro,
                    Dinheiro.de(valorMensal),
                    Dinheiro.de(cobertura)
            );
            return (Seguro) produtoRepository.inserir(seguro);
        });
    }

    public void cancelarProduto(UUID produtoId) {
        transactionRunner.executeVoid(() -> {
            ProdutoBancario produto = buscarPorId(produtoId);
            produto.cancelar();
            produtoRepository.salvar(produto);
        });
    }

    public ProdutoBancario buscarPorId(UUID produtoId) {
        ValidacaoException.exigirNaoNulo(produtoId, "produtoId");
        return produtoRepository.buscarPorId(produtoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado: " + produtoId));
    }

    public List<ProdutoBancario> listarPorCliente(UUID clienteId) {
        ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        return produtoRepository.listarPorCliente(clienteId);
    }

    public List<ProdutoBancario> listarTodos() {
        return produtoRepository.listarTodos();
    }

    public Pagina<ProdutoBancario> listarTodosPaginado(Paginacao paginacao) {
        ValidacaoException.exigirNaoNulo(paginacao, "paginacao");
        return produtoRepository.listarPaginado(paginacao);
    }

    private <T extends ProdutoBancario> T buscarProdutoTipado(UUID produtoId, Class<T> tipoEsperado) {
        ProdutoBancario produto = buscarPorId(produtoId);
        if (!tipoEsperado.isInstance(produto)) {
            throw new RegraNegocioException(
                    "Produto " + produtoId + " não é do tipo " + tipoEsperado.getSimpleName() + "."
            );
        }
        return tipoEsperado.cast(produto);
    }

    private void exigirClienteAtivo(UUID clienteId) {
        ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        Cliente cliente = clienteRepository.buscarPorId(clienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado: " + clienteId));
        if (!cliente.isAtivo()) {
            throw new RegraNegocioException("Cliente inativo não pode contratar produtos bancários.");
        }
    }
}
