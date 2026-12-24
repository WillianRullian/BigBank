package com.bigbank.application.usecase;

import com.bigbank.application.dto.AtualizarClienteCommand;
import com.bigbank.application.dto.CadastrarClienteCommand;
import com.bigbank.application.dto.Pagina;
import com.bigbank.application.dto.Paginacao;
import com.bigbank.application.exception.ConflitoNegocioException;
import com.bigbank.application.exception.RecursoNaoEncontradoException;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.PasswordHasher;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.Emprestimo;
import com.bigbank.domain.model.produto.ProdutoBancario;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso para cadastro, atualização, consulta e desativação segura de clientes.
 */
public class GerenciarClienteUseCase {

    private final ClienteRepository clienteRepository;
    private final ContaRepository contaRepository;
    private final ProdutoRepository produtoRepository;
    private final PasswordHasher passwordHasher;
    private final TransactionRunner transactionRunner;

    public GerenciarClienteUseCase(
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            ProdutoRepository produtoRepository,
            PasswordHasher passwordHasher,
            TransactionRunner transactionRunner
    ) {
        this.clienteRepository = Objects.requireNonNull(clienteRepository, "clienteRepository");
        this.contaRepository = Objects.requireNonNull(contaRepository, "contaRepository");
        this.produtoRepository = Objects.requireNonNull(produtoRepository, "produtoRepository");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
        this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    }

    public Cliente cadastrar(CadastrarClienteCommand comando) {
        ValidacaoException.exigirNaoNulo(comando, "comando");
        AutenticarUsuarioUseCase.validarForcaSenha(comando.senha());

        Cpf cpf = new Cpf(comando.cpf());
        Email email = new Email(comando.email());

        if (clienteRepository.existePorCpf(cpf)) {
            throw new ConflitoNegocioException("Já existe um cliente cadastrado com o CPF informado.");
        }
        if (clienteRepository.existePorEmail(email)) {
            throw new ConflitoNegocioException("Já existe um cliente cadastrado com o e-mail informado.");
        }

        String senhaHash = passwordHasher.hash(comando.senha());
        Cliente novoCliente = Cliente.criar(
                comando.nome(),
                cpf,
                comando.dataNascimento(),
                comando.endereco(),
                comando.telefone(),
                email,
                senhaHash
        );
        return clienteRepository.inserir(novoCliente);
    }

    public Cliente atualizar(UUID clienteId, AtualizarClienteCommand comando) {
        ValidacaoException.exigirNaoNulo(comando, "comando");
        return transactionRunner.execute(() -> {
            Cliente cliente = buscarPorId(clienteId);
            Email novoEmail = new Email(comando.email());

            clienteRepository.buscarPorEmail(novoEmail)
                    .filter(outro -> !outro.getId().equals(clienteId))
                    .ifPresent(_ -> {
                        throw new ConflitoNegocioException("E-mail já está em uso por outro cliente.");
                    });

            cliente.atualizarDadosCadastrais(comando.nome(), comando.endereco(), comando.telefone(), novoEmail);
            return clienteRepository.salvar(cliente);
        });
    }

    public Cliente buscarPorId(UUID clienteId) {
        ValidacaoException.exigirNaoNulo(clienteId, "clienteId");
        return clienteRepository.buscarPorId(clienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado: " + clienteId));
    }

    public List<Cliente> listar(boolean apenasAtivos) {
        return clienteRepository.listarTodos(apenasAtivos);
    }

    public Pagina<Cliente> listarPaginado(boolean apenasAtivos, Paginacao paginacao) {
        ValidacaoException.exigirNaoNulo(paginacao, "paginacao");
        return clienteRepository.listarPaginado(apenasAtivos, paginacao);
    }

    /**
     * Desativa um cliente após verificar ausência de saldo em contas e pendências em produtos de crédito.
     */
    public void desativar(UUID clienteId) {
        transactionRunner.executeVoid(() -> {
            // Ordem global de locks: Cliente -> Contas (numeroConta ASC) -> Produtos (id ASC)
            Cliente cliente = buscarPorId(clienteId);
            if (!cliente.isAtivo()) {
                return;
            }

            List<Conta> contas = contaRepository.listarPorCliente(clienteId);
            boolean possuiSaldoPendente = contas.stream().anyMatch(c -> !c.getSaldo().isZero());
            if (possuiSaldoPendente) {
                throw new ConflitoNegocioException(
                        "Cliente possui conta(s) com saldo diferente de zero e não pode ser desativado."
                );
            }

            List<ProdutoBancario> produtos = produtoRepository.listarPorCliente(clienteId);
            for (ProdutoBancario produto : produtos) {
                validarSemPendenciaProduto(produto);
            }

            for (Conta conta : contas) {
                if (conta.isAtiva()) {
                    conta.desativar();
                    contaRepository.salvar(conta);
                }
            }
            for (ProdutoBancario produto : produtos) {
                if (produto.isAtivo()) {
                    produto.cancelar();
                    produtoRepository.salvar(produto);
                }
            }

            cliente.desativar();
            clienteRepository.salvar(cliente);
        });
    }

    private static void validarSemPendenciaProduto(ProdutoBancario produto) {
        switch (produto) {
            case CartaoCredito cartao when cartao.getFaturaAtual().isPositivo() -> throw new ConflitoNegocioException(
                    "Cliente possui cartão com fatura em aberto (" + cartao.getFaturaAtual().valor() + ")."
            );
            case Emprestimo emprestimo when emprestimo.isAtivo() -> throw new ConflitoNegocioException(
                    "Cliente possui empréstimo ativo pendente de quitação."
            );
            default -> {
                // Investimentos e seguros ativos podem ser encerrados em cascata controlada
            }
        }
    }
}
