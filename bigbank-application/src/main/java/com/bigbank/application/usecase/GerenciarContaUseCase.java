package com.bigbank.application.usecase;

import com.bigbank.application.dto.AtorAutenticado;
import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.dto.TitularResumoDto;
import com.bigbank.application.dto.TransferirCommand;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.application.port.TransacaoRepository;
import com.bigbank.domain.exception.RegraNegocioException;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.conta.TipoTransacao;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.TaxaPercentual;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso para abertura, movimentações, transferências atômicas, rendimentos/taxas e extrato de contas.
 */
public class GerenciarContaUseCase {

    private final ContaRepository contaRepository;
    private final ClienteRepository clienteRepository;
    private final TransacaoRepository transacaoRepository;
    private final TransactionRunner transactionRunner;
    private final Clock clock;

    public GerenciarContaUseCase(
            ContaRepository contaRepository,
            ClienteRepository clienteRepository,
            TransacaoRepository transacaoRepository,
            TransactionRunner transactionRunner,
            Clock clock
    ) {
        this.contaRepository = Objects.requireNonNull(contaRepository, "contaRepository");
        this.clienteRepository = Objects.requireNonNull(clienteRepository, "clienteRepository");
        this.transacaoRepository = Objects.requireNonNull(transacaoRepository, "transacaoRepository");
        this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ContaCorrente abrirContaCorrente(
            UUID clienteId,
            BigDecimal limiteChequeEspecial,
            BigDecimal taxaManutencaoMensal
    ) {
        return transactionRunner.execute(() -> {
            exigirClienteAtivo(clienteId);
            long numeroConta = contaRepository.proximoNumeroConta();
            ContaCorrente conta = ContaCorrente.abrir(
                    numeroConta,
                    clienteId,
                    Dinheiro.de(limiteChequeEspecial),
                    Dinheiro.de(taxaManutencaoMensal),
                    Instant.now(clock)
            );
            return (ContaCorrente) contaRepository.inserir(conta);
        });
    }

    public ContaPoupanca abrirContaPoupanca(
            UUID clienteId,
            BigDecimal taxaRendimentoPercentual,
            int diaRendimento
    ) {
        return transactionRunner.execute(() -> {
            exigirClienteAtivo(clienteId);
            long numeroConta = contaRepository.proximoNumeroConta();
            ContaPoupanca conta = ContaPoupanca.abrir(
                    numeroConta,
                    clienteId,
                    TaxaPercentual.dePercentual(taxaRendimentoPercentual),
                    diaRendimento,
                    Instant.now(clock)
            );
            return (ContaPoupanca) contaRepository.inserir(conta);
        });
    }

    public Conta buscarPorNumero(long numeroConta) {
        return contaRepository.buscarPorNumero(numeroConta)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada: " + numeroConta));
    }

    public TitularResumoDto buscarTitularResumo(long numeroConta) {
        return transactionRunner.executeReadOnly(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            if (!conta.isAtiva()) {
                throw new RecursoNaoEncontradoException("Conta não encontrada ou inativa.");
            }
            Cliente titular = clienteRepository.buscarPorId(conta.getClienteId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado: " + conta.getClienteId()));
            return new TitularResumoDto(
                    conta.getNumeroConta(),
                    conta.getTipo(),
                    conta.isAtiva(),
                    titular.getNome(),
                    mascararCpf(titular.getCpf())
            );
        });
    }

    private static String mascararCpf(Cpf cpf) {
        String digitos = cpf.valor();
        return "***." + digitos.substring(3, 6) + "." + digitos.substring(6, 9) + "-**";
    }

    public List<Conta> listarPorCliente(UUID clienteId) {
        ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        return contaRepository.listarPorCliente(clienteId);
    }

    public List<Conta> listarTodas() {
        return contaRepository.listarTodas();
    }

    public Pagina<Conta> listarTodasPaginado(Paginacao paginacao) {
        ValidacaoException.exigirNaoNulo(paginacao, "paginacao");
        return contaRepository.listarPaginado(paginacao);
    }

    public Conta depositar(long numeroConta, BigDecimal valor) {
        return depositar(numeroConta, valor, null);
    }

    public Conta depositar(long numeroConta, BigDecimal valor, AtorAutenticado ator) {
        return transactionRunner.execute(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            if (ator != null) {
                ator.exigirAcessoAoTitular(conta.getClienteId());
            }
            conta.depositar(Dinheiro.de(valor), Instant.now(clock));
            return contaRepository.salvar(conta);
        });
    }

    public Conta sacar(long numeroConta, BigDecimal valor) {
        return sacar(numeroConta, valor, null);
    }

    public Conta sacar(long numeroConta, BigDecimal valor, AtorAutenticado ator) {
        return transactionRunner.execute(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            if (ator != null) {
                ator.exigirAcessoAoTitular(conta.getClienteId());
            }
            conta.sacar(Dinheiro.de(valor), Instant.now(clock));
            return contaRepository.salvar(conta);
        });
    }

    public UUID transferir(TransferirCommand comando) {
        return transferir(comando, null);
    }

    public UUID transferir(TransferirCommand comando, AtorAutenticado ator) {
        ValidacaoException.exigirNaoNulo(comando, "comando");
        ValidacaoException.exigir(
                comando.contaOrigem() != comando.contaDestino(),
                "Conta de origem e destino devem ser distintas."
        );
        Dinheiro valor = Dinheiro.de(comando.valor()).exigirPositivo("valor");
        String descricao = ValidacaoException.exigirTextoObrigatorio(comando.descricao(), "descricao");

        return transactionRunner.execute(() -> {
            Conta origem;
            Conta destino;
            // Ordena o carregamento pelo número da conta para evitar deadlocks em transferências concorrentes
            if (comando.contaOrigem() < comando.contaDestino()) {
                origem = buscarPorNumero(comando.contaOrigem());
                if (ator != null) {
                    ator.exigirAcessoAoTitular(origem.getClienteId());
                }
                destino = buscarPorNumero(comando.contaDestino());
            } else {
                destino = buscarPorNumero(comando.contaDestino());
                origem = buscarPorNumero(comando.contaOrigem());
                if (ator != null) {
                    ator.exigirAcessoAoTitular(origem.getClienteId());
                }
            }

            UUID transferenciaId = UUID.randomUUID();
            Instant agora = Instant.now(clock);
            origem.debitarTransferencia(valor, transferenciaId, descricao, agora);
            destino.creditarTransferencia(valor, transferenciaId, descricao, agora);

            contaRepository.salvar(origem);
            contaRepository.salvar(destino);
            return transferenciaId;
        });
    }

    public ContaCorrente aplicarTaxaManutencao(long numeroConta) {
        return transactionRunner.execute(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            if (!(conta instanceof ContaCorrente corrente)) {
                throw new RegraNegocioException("Taxa de manutenção aplica-se apenas à Conta Corrente.");
            }
            corrente.aplicarTaxaManutencao(Instant.now(clock));
            return (ContaCorrente) contaRepository.salvar(corrente);
        });
    }

    public Dinheiro aplicarRendimento(long numeroConta) {
        return transactionRunner.execute(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            if (!(conta instanceof ContaPoupanca poupanca)) {
                throw new RegraNegocioException("Rendimento aplica-se apenas à Conta Poupança.");
            }
            Dinheiro rendimento = poupanca.aplicarRendimento(LocalDate.now(clock), Instant.now(clock));
            contaRepository.salvar(poupanca);
            return rendimento;
        });
    }

    public void encerrarConta(long numeroConta) {
        transactionRunner.executeVoid(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            conta.desativar();
            contaRepository.salvar(conta);
        });
    }

    public List<Transacao> consultarExtrato(long numeroConta, Instant inicio, Instant fim, TipoTransacao tipo) {
        buscarPorNumero(numeroConta);
        validarIntervaloExtrato(inicio, fim);
        return transacaoRepository.listarPorConta(numeroConta, inicio, fim, tipo);
    }

    public Pagina<Transacao> consultarExtratoPaginado(
            long numeroConta,
            Instant inicio,
            Instant fim,
            TipoTransacao tipo,
            Paginacao paginacao
    ) {
        return consultarExtratoPaginado(numeroConta, inicio, fim, tipo, paginacao, null);
    }

    public Pagina<Transacao> consultarExtratoPaginado(
            long numeroConta,
            Instant inicio,
            Instant fim,
            TipoTransacao tipo,
            Paginacao paginacao,
            AtorAutenticado ator
    ) {
        ValidacaoException.exigirNaoNulo(paginacao, "paginacao");
        return transactionRunner.executeReadOnly(() -> {
            Conta conta = buscarPorNumero(numeroConta);
            if (ator != null) {
                ator.exigirAcessoAoTitular(conta.getClienteId());
            }
            validarIntervaloExtrato(inicio, fim);
            return transacaoRepository.listarPorContaPaginado(numeroConta, inicio, fim, tipo, paginacao);
        });
    }

    private static void validarIntervaloExtrato(Instant inicio, Instant fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ValidacaoException("Data inicial do extrato não pode ser posterior à data final.");
        }
    }

    private void exigirClienteAtivo(UUID clienteId) {
        ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        Cliente cliente = clienteRepository.buscarPorId(clienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado: " + clienteId));
        if (!cliente.isAtivo()) {
            throw new RegraNegocioException("Não é possível abrir conta para cliente inativo.");
        }
    }
}
