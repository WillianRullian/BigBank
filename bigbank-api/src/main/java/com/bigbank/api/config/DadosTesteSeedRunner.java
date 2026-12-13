package com.bigbank.api.config;

import com.bigbank.application.dto.CadastrarClienteCommand;
import com.bigbank.application.dto.TransferirCommand;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.GestorRepository;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransactionRunner;
import com.bigbank.application.usecase.AutenticarUsuarioUseCase;
import com.bigbank.application.usecase.GerenciarClienteUseCase;
import com.bigbank.application.usecase.GerenciarContaUseCase;
import com.bigbank.application.usecase.GerenciarProdutoUseCase;
import com.bigbank.domain.exception.ValidacaoException;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.Emprestimo;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.UUID;

/**
 * Provisiona de forma idempotente e atômica dados de desenvolvimento e teste (gestor admin, cliente demo,
 * contas, transações e produtos bancários) quando {@code bigbank.seed.enabled=true}.
 *
 * <p>O seed é bloqueado em perfis de produção ({@code prod}/{@code production}) e utiliza exclusivamente
 * os casos de uso da aplicação para manter a arquitetura hexagonal e todas as invariantes de domínio.</p>
 */
@Component
@Order(20)
public class DadosTesteSeedRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DadosTesteSeedRunner.class);

    private final BigBankProperties properties;
    private final Environment environment;
    private final Clock clock;
    private final GestorRepository gestorRepository;
    private final ClienteRepository clienteRepository;
    private final ContaRepository contaRepository;
    private final ProdutoRepository produtoRepository;
    private final TransactionRunner transactionRunner;
    private final AutenticarUsuarioUseCase autenticarUsuarioUseCase;
    private final GerenciarClienteUseCase gerenciarClienteUseCase;
    private final GerenciarContaUseCase gerenciarContaUseCase;
    private final GerenciarProdutoUseCase gerenciarProdutoUseCase;

    public DadosTesteSeedRunner(
            BigBankProperties properties,
            Environment environment,
            Clock clock,
            GestorRepository gestorRepository,
            ClienteRepository clienteRepository,
            ContaRepository contaRepository,
            ProdutoRepository produtoRepository,
            TransactionRunner transactionRunner,
            AutenticarUsuarioUseCase autenticarUsuarioUseCase,
            GerenciarClienteUseCase gerenciarClienteUseCase,
            GerenciarContaUseCase gerenciarContaUseCase,
            GerenciarProdutoUseCase gerenciarProdutoUseCase
    ) {
        this.properties = properties;
        this.environment = environment;
        this.clock = clock;
        this.gestorRepository = gestorRepository;
        this.clienteRepository = clienteRepository;
        this.contaRepository = contaRepository;
        this.produtoRepository = produtoRepository;
        this.transactionRunner = transactionRunner;
        this.autenticarUsuarioUseCase = autenticarUsuarioUseCase;
        this.gerenciarClienteUseCase = gerenciarClienteUseCase;
        this.gerenciarContaUseCase = gerenciarContaUseCase;
        this.gerenciarProdutoUseCase = gerenciarProdutoUseCase;
    }

    @Override
    public void run(ApplicationArguments args) {
        executarSeed();
    }

    /**
     * Executa o provisionamento idempotente e atômico de dados de teste quando habilitado nas propriedades.
     */
    public void executarSeed() {
        BigBankProperties.Seed seed = properties.seed();
        if (seed == null || !seed.enabled()) {
            return;
        }
        if (isPerfilProducaoAtivo()) {
            throw new IllegalStateException(
                    "Seed de dados de teste não pode ser executado em perfil de produção ('prod'/'production')."
            );
        }

        AdminConfig adminConfig = validarAdmin(seed.admin());
        ClienteConfig clienteConfig = validarCliente(seed.cliente());

        transactionRunner.execute(() -> {
            provisionarAdmin(adminConfig);
            Cliente clienteDemo = provisionarClienteDemo(clienteConfig);
            provisionarCarteiraDemo(clienteDemo);
            return null;
        });
    }

    private boolean isPerfilProducaoAtivo() {
        if (environment.acceptsProfiles(Profiles.of("prod", "production"))) {
            return true;
        }
        return contemPerfilProducao(environment.getActiveProfiles())
                || contemPerfilProducao(environment.getDefaultProfiles());
    }

    private static boolean contemPerfilProducao(String[] perfis) {
        if (perfis == null) {
            return false;
        }
        for (String perfil : perfis) {
            if (perfil == null) {
                continue;
            }
            String normalizado = perfil.trim().toLowerCase(Locale.ROOT);
            if ("prod".equals(normalizado) || "production".equals(normalizado)) {
                return true;
            }
        }
        return false;
    }

    private static AdminConfig validarAdmin(BigBankProperties.Seed.Admin admin) {
        if (admin == null) {
            throw new IllegalStateException("Configuração 'bigbank.seed.admin' é obrigatória quando o seed está habilitado.");
        }
        String matricula = exigirTexto(admin.matricula(), "bigbank.seed.admin.matricula");
        String nome = exigirTexto(admin.nome(), "bigbank.seed.admin.nome");
        String login = exigirTexto(admin.login(), "bigbank.seed.admin.login").toLowerCase(Locale.ROOT);
        String senha = exigirSenha(admin.senha(), "bigbank.seed.admin.senha");
        return new AdminConfig(matricula, nome, login, senha);
    }

    private static ClienteConfig validarCliente(BigBankProperties.Seed.ClienteDemo cliente) {
        if (cliente == null) {
            throw new IllegalStateException("Configuração 'bigbank.seed.cliente' é obrigatória quando o seed está habilitado.");
        }
        String nome = exigirTexto(cliente.nome(), "bigbank.seed.cliente.nome");
        String cpfTexto = exigirTexto(cliente.cpf(), "bigbank.seed.cliente.cpf");
        String dataNascimentoTexto = exigirTexto(cliente.dataNascimento(), "bigbank.seed.cliente.data-nascimento");
        String endereco = exigirTexto(cliente.endereco(), "bigbank.seed.cliente.endereco");
        String telefone = exigirTexto(cliente.telefone(), "bigbank.seed.cliente.telefone");
        String emailTexto = exigirTexto(cliente.email(), "bigbank.seed.cliente.email");
        String senha = exigirSenha(cliente.senha(), "bigbank.seed.cliente.senha");

        Cpf cpf = parseCpf(cpfTexto);
        LocalDate dataNascimento = parseDataNascimento(dataNascimentoTexto);
        Email email = parseEmail(emailTexto);

        return new ClienteConfig(nome, cpf, dataNascimento, endereco, telefone, email, senha);
    }

    private static Cpf parseCpf(String cpfTexto) {
        try {
            return new Cpf(cpfTexto);
        } catch (ValidacaoException ex) {
            throw new IllegalStateException("Propriedade 'bigbank.seed.cliente.cpf' inválida: " + ex.getMessage(), ex);
        }
    }

    private static LocalDate parseDataNascimento(String dataTexto) {
        try {
            return LocalDate.parse(dataTexto);
        } catch (DateTimeParseException ex) {
            throw new IllegalStateException(
                    "Propriedade 'bigbank.seed.cliente.data-nascimento' inválida (esperado yyyy-MM-dd): " + dataTexto,
                    ex
            );
        }
    }

    private static Email parseEmail(String emailTexto) {
        try {
            return new Email(emailTexto);
        } catch (ValidacaoException ex) {
            throw new IllegalStateException("Propriedade 'bigbank.seed.cliente.email' inválida: " + ex.getMessage(), ex);
        }
    }

    private void provisionarAdmin(AdminConfig admin) {
        if (gestorRepository.existePorLogin(admin.login())) {
            return;
        }
        if (gestorRepository.existePorMatriculaFuncional(admin.matricula())) {
            LOG.info(
                    "Gestor com matrícula funcional '{}' já existente; provisionamento do admin '{}' ignorado.",
                    admin.matricula(),
                    admin.login()
            );
            return;
        }
        autenticarUsuarioUseCase.cadastrarGestor(admin.matricula(), admin.nome(), admin.login(), admin.senha());
        LOG.info("Gestor administrador provisionado via seed para login '{}'.", admin.login());
    }

    private Cliente provisionarClienteDemo(ClienteConfig cliente) {
        return clienteRepository.buscarPorEmail(cliente.email())
                .or(() -> clienteRepository.buscarPorCpf(cliente.cpf()))
                .orElseGet(() -> {
                    Cliente criado = gerenciarClienteUseCase.cadastrar(new CadastrarClienteCommand(
                            cliente.nome(),
                            cliente.cpf().valor(),
                            cliente.dataNascimento(),
                            cliente.endereco(),
                            cliente.telefone(),
                            cliente.email().valor(),
                            cliente.senha()
                    ));
                    LOG.info("Cliente de teste provisionado via seed para e-mail '{}'.", cliente.email().valor());
                    return criado;
                });
    }

    private void provisionarCarteiraDemo(Cliente clienteDemo) {
        if (!clienteDemo.isAtivo()) {
            LOG.warn(
                    "Cliente de teste '{}' encontrado inativo; seed de carteira ignorado.",
                    clienteDemo.getEmail().valor()
            );
            return;
        }

        UUID clienteId = clienteDemo.getId();
        if (!contaRepository.listarPorCliente(clienteId).isEmpty()
                || !produtoRepository.listarPorCliente(clienteId).isEmpty()) {
            LOG.info(
                    "Carteira de dados de teste já existente para '{}'; seed de contas e produtos ignorado.",
                    clienteDemo.getEmail().valor()
            );
            return;
        }

        ContaCorrente contaCorrente = gerenciarContaUseCase.abrirContaCorrente(
                clienteId,
                new BigDecimal("2500.00"),
                new BigDecimal("29.90")
        );
        ContaPoupanca contaPoupanca = gerenciarContaUseCase.abrirContaPoupanca(
                clienteId,
                new BigDecimal("0.50"),
                10
        );

        gerenciarContaUseCase.depositar(contaCorrente.getNumeroConta(), new BigDecimal("5000.00"));
        gerenciarContaUseCase.depositar(contaPoupanca.getNumeroConta(), new BigDecimal("800.00"));
        gerenciarContaUseCase.sacar(contaCorrente.getNumeroConta(), new BigDecimal("200.00"));
        gerenciarContaUseCase.transferir(new TransferirCommand(
                contaCorrente.getNumeroConta(),
                contaPoupanca.getNumeroConta(),
                new BigDecimal("1200.00"),
                "Reserva mensal para poupança"
        ));
        gerenciarContaUseCase.aplicarTaxaManutencao(contaCorrente.getNumeroConta());

        CartaoCredito cartao = gerenciarProdutoUseCase.contratarCartao(
                clienteId,
                YearMonth.now(clock).plusYears(4),
                new BigDecimal("8000.00")
        );
        gerenciarProdutoUseCase.realizarCompraCartao(cartao.getId(), new BigDecimal("650.00"));
        gerenciarProdutoUseCase.realizarCompraCartao(cartao.getId(), new BigDecimal("320.50"));
        gerenciarProdutoUseCase.pagarFaturaCartao(
                cartao.getId(),
                contaCorrente.getNumeroConta(),
                new BigDecimal("450.00")
        );

        Emprestimo emprestimo = gerenciarProdutoUseCase.contratarEmprestimo(
                clienteId,
                new BigDecimal("10000.00"),
                new BigDecimal("2.50"),
                24
        );
        gerenciarProdutoUseCase.pagarParcelaEmprestimo(emprestimo.getId());
        gerenciarProdutoUseCase.pagarParcelaEmprestimo(emprestimo.getId());

        gerenciarProdutoUseCase.contratarInvestimento(
                clienteId,
                "Tesouro Selic 2029",
                new BigDecimal("3500.00"),
                new BigDecimal("0.85")
        );
        gerenciarProdutoUseCase.contratarSeguro(
                clienteId,
                "Seguro Vida e Proteção Financeira",
                new BigDecimal("49.90"),
                new BigDecimal("150000.00")
        );

        LOG.info(
                "Dados de teste provisionados para '{}': contas {} (corrente) e {} (poupança), movimentações de exemplo e 4 produtos bancários.",
                clienteDemo.getEmail().valor(),
                contaCorrente.getNumeroConta(),
                contaPoupanca.getNumeroConta()
        );
    }

    private static String exigirTexto(String valor, String propriedade) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Propriedade obrigatória de seed não configurada: " + propriedade);
        }
        return valor.trim();
    }

    private static String exigirSenha(String valor, String propriedade) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Propriedade obrigatória de seed não configurada: " + propriedade);
        }
        return valor;
    }

    private record AdminConfig(String matricula, String nome, String login, String senha) {
    }

    private record ClienteConfig(
            String nome,
            Cpf cpf,
            LocalDate dataNascimento,
            String endereco,
            String telefone,
            Email email,
            String senha
    ) {
    }
}
